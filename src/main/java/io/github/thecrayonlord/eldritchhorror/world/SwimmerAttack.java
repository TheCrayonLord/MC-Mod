package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.Phase;
import io.github.thecrayonlord.eldritchhorror.core.KrakenGrab;
import io.github.thecrayonlord.eldritchhorror.core.KrakenGrab.End;
import io.github.thecrayonlord.eldritchhorror.core.KrakenGrab.Waters;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenTentacleEntity;
import io.github.thecrayonlord.eldritchhorror.entity.TentaclePlace;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.net.SwimmerHoldPayload;
import java.util.List;
import java.util.OptionalDouble;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The kraken's taking one swimmer. {@link KrakenGrab} says how it goes, and this does it: it moves the body, sends up one
 * tentacle from the crown, drags them to the beak with it and bites them there. Only cutting that tentacle frees them, and
 * until then they can get onto nothing. It is not saved, and its parts go of themselves if it is lost.
 *
 * <p>One who jumps out of a boat that is held is taken by a tentacle of that encounter, without a warning. Then this is
 * a part of that encounter, and so is the body.
 */
public final class SwimmerAttack implements KrakenVisit {
	/** Its tags say that no shield stops it, and that each bite counts however soon it follows on another blow. */
	public static final ResourceKey<DamageType> BEAK = ResourceKey.create(Registries.DAMAGE_TYPE,
			EldritchHorror.id("kraken_beak"));
	/** How often it is looked at who can see the tentacle, in ticks. */
	private static final int HORROR_INTERVAL = 10;
	/** On how many sides of the crown the tentacle may grow. */
	private static final int SIDES = 16;
	/** How far the nearest part of them is from the middle of the beak at the end of their way, in blocks. */
	private static final double IN_THE_BEAK = 0.3;
	/** So much farther off than it can bite, in blocks, the beak begins to open. */
	private static final double OPENS_FROM = 5;
	/** One whose feet are no higher than this above a block stands on it. */
	private static final double UNDERFOOT = 0.1;
	/** How far apart the places on their way are at which it is looked whether they can strike the tentacle. */
	private static final double STEP = 1;

	private final ServerLevel level;
	private final ServerPlayer swimmer;
	private final HorrorConfig c;
	private final KrakenShade shade;
	/** Whether the body is there for the boat that they jumped out of. */
	private final boolean partOfAnother;
	private KrakenGrab.State state;
	private @Nullable KrakenTentacleEntity tentacle;
	/** On which side of the crown that grows, in radians from the east to the south. */
	private double side;
	/** Null until the tentacle comes for them. From then on they are held. */
	private @Nullable SwimmerTether tether;
	/** How tall they were when it took hold of them. Their client could make them shorter and taller as it likes. */
	private double height;
	/** Whether they got away from it without having earned it, so that they are not to be spared another. */
	private boolean fled;
	private boolean moved;
	private boolean movedByAnOperator;
	private SwimmerHoldPayload told = SwimmerHoldPayload.FREE;
	private int ticks;

	/** Comes for a swimmer, with a warning. */
	SwimmerAttack(ServerPlayer swimmer, HorrorConfig c) {
		this.level = swimmer.level();
		this.swimmer = swimmer;
		this.c = c;
		this.shade = new KrakenShade(level, swimmer.getYRot(), List.of(swimmer), c);
		this.partOfAnother = false;
		this.state = KrakenGrab.at(Phase.STIRRING);
	}

	/** Takes a swimmer at once with a tentacle that is up, or on its way, and grows from this side of the body. */
	SwimmerAttack(ServerPlayer swimmer, KrakenTentacleEntity tentacle, KrakenShade shade, double side, HorrorConfig c) {
		this.level = swimmer.level();
		this.swimmer = swimmer;
		this.c = c;
		this.shade = shade;
		this.partOfAnother = true;
		this.tentacle = tentacle;
		this.side = side;
		takeHold();
		this.state = KrakenGrab.at(Phase.GRIPPING);
		tentacle.prepareForSwimmer(c);
	}

	private void takeHold() {
		takeOffMount();
		tether = new SwimmerTether(swimmer, c);
		height = swimmer.getBbHeight();
	}

	public ServerPlayer swimmer() {
		return swimmer;
	}

	public KrakenGrab.State state() {
		return state;
	}

	@Override
	public ServerLevel level() {
		return level;
	}

	@Override
	public Vec3 place() {
		return swimmer.position();
	}

	@Override
	public KrakenShade shade() {
		return shade;
	}

	@Override
	public boolean isFor(ServerPlayer p) {
		return p == swimmer;
	}

	@Override
	public boolean holds(ServerPlayer p) {
		return tether != null && isFor(p) && !isOver();
	}

	@Override
	public boolean isOver() {
		return state.phase() == Phase.ENDED;
	}

	@Override
	public void onLeave(ServerPlayer p) {
		if (p != swimmer || isOver()) {
			return;
		}
		if (tether != null || slipsAway() || !p.isAlive()) {
			// Else this would be a cheap way out of being eaten.
			fled = true;
			KrakenDirector.endGrace(p);
		} else {
			KrakenDirector.startGrace(p, c);
		}
	}

	/** The server then moves the player, so {@link #onMoved} hears of it as well. */
	@Override
	public void onTeleport(Entity entity) {
		movedByAnOperator |= entity == swimmer;
	}

	@Override
	public void onMoved(ServerPlayer p) {
		moved |= p == swimmer;
	}

	@Override
	public void onFrozen() {
		if (tether != null) {
			end();
		}
	}

	@Override
	public void tick() {
		if (isOver()) {
			return;
		}
		if (level.getDifficulty() == Difficulty.PEACEFUL) {
			end();
			return;
		}
		if (tether != null && !GauntDirector.isCarried(swimmer)) {
			takeOffMount();
		}
		boolean there = isThere();
		fled |= !there && slipsAway();
		if (there && tether != null) {
			// It is the kraken that has them hang there, if anything seems to.
			swimmer.connection.resetFlyingTicks();
			// First of all, so that nothing is judged by where a client only claims to have brought them.
			if (state.phase() == Phase.GRIPPING) {
				tether.pull(swimmer, endOfTheWay(height, shade));
			} else {
				tether.hold(swimmer);
			}
		}
		boolean cut = tentacle != null && tentacle.isDeadOrDying();
		if (tentacle != null && !cut && tentacle.isRemoved()) {
			end();
			return;
		}
		Phase before = state.phase();
		state = KrakenGrab.next(state, there, before == Phase.STIRRING && there ? waters() : Waters.OPEN, cut, isAtBeak(), c);
		if (isOver()) {
			finish();
			if (state.end() != End.LET_GO) {
				startGrace();
			}
			return;
		}
		if (before == Phase.STIRRING) {
			shade.passUnder(swimmer.position(), state.phase(), state.ticksInPhase());
			if (state.phase() == Phase.RISING && !rise()) {
				// It had no way to come, so this is not counted as an encounter to be spared another for.
				state = KrakenGrab.ended(End.LET_GO);
				finish();
				return;
			}
		} else if (!partOfAnother) {
			shade.stay();
			shade.guard(p -> isFor(p));
		}
		if (tentacle != null) {
			hold(tentacle);
			if (++ticks % HORROR_INTERVAL == 0) {
				KrakenAttack.markThoseWhoSee(level, Stream.of(tentacle), c);
			}
			if (state.bitten()) {
				shade.bite();
				swimmer.hurtServer(level, level.damageSources().source(BEAK, tentacle), (float) c.kraken().biteDamage());
			}
		}
	}

	private Waters waters() {
		return KrakenDirector.isSwimmingOnItsWaters(swimmer, c) ? Waters.OPEN
				: shade.isDeepUnder(KrakenDirector.placeInWater(swimmer)) && !isOnDryGround() ? Waters.COVERED : Waters.SHALLOW;
	}

	/** As in a house under the sea, which is as good as land, on foot or riding. One who leaps out of the water is not. */
	private boolean isOnDryGround() {
		Entity stands = swimmer.getRootVehicle();
		return !KrakenDirector.isInWater(swimmer)
				&& !level.noBlockCollision(stands, stands.getBoundingBox().move(0, -UNDERFOOT, 0));
	}

	/** Off whatever they ride. Not as they would get off it themselves, which would move them as well. */
	private void takeOffMount() {
		if (swimmer.isPassenger()) {
			swimmer.removeVehicle();
		}
	}

	/**
	 * Whether they are gone in a way that wins them no peace: in a boat, for which it comes by its own rules, taken by a
	 * night-gaunt, or elsewhere in the same world by an ender pearl or the like.
	 */
	private boolean slipsAway() {
		return KrakenDirector.isAboard(swimmer) || moved && !movedByAnOperator && swimmer.level() == level;
	}

	/** In a boat they are out of the water. */
	private boolean isThere() {
		return !moved && swimmer.isAlive() && !swimmer.isRemoved() && swimmer.level() == level
				&& !KrakenDirector.isAboard(swimmer) && !swimmer.isCreative() && !swimmer.isSpectator();
	}

	private boolean isAtBeak() {
		return state.phase() == Phase.GRIPPING && tether != null
				&& (tether.isAtTheEnd() || fromBeak() <= c.kraken().biteReach());
	}

	/** How far the nearest part of them is from the middle of the beak. */
	private double fromBeak() {
		return Math.sqrt(swimmer.getBoundingBox().distanceToSqr(shade.beak()));
	}

	/** Where their feet are once all of them is at the beak. It may be above them or below. */
	private static Vec3 endOfTheWay(double height, KrakenShade shade) {
		return shade.beak().add(0, shade.isAbovePrey() ? -IN_THE_BEAK - height : IN_THE_BEAK, 0);
	}

	/** Sends up a tentacle on a side where they can strike it. False if there is none, or no way to the beak. */
	private boolean rise() {
		double turn = level.getRandom().nextDouble() * 2 * Math.PI;
		OptionalDouble free = IntStream.range(0, SIDES).mapToDouble(i -> turn + i * 2 * Math.PI / SIDES)
				.filter(way -> canTake(swimmer, shade, way)).findFirst();
		Vec3 beak = shade.beak();
		tentacle = free.isEmpty() || !level.isPositionEntityTicking(BlockPos.containing(beak)) ? null
				: ModEntities.KRAKEN_TENTACLE.create(level, EntitySpawnReason.EVENT);
		if (tentacle == null) {
			return false;
		}
		side = free.getAsDouble();
		takeHold();
		tentacle.prepare(c);
		tentacle.prepareForSwimmer(c);
		hold(tentacle);
		level.addFreshEntity(tentacle);
		KrakenAttack.playRise(level, swimmer.position());
		return true;
	}

	/**
	 * Whether a tentacle on this side of the crown could take this swimmer. There has to be water all the way to the beak,
	 * and nothing in between that would keep them from striking it, as rock would, or kelp.
	 */
	static boolean canTake(ServerPlayer swimmer, KrakenShade shade, double side) {
		ServerLevel level = swimmer.level();
		Vec3 from = KrakenDirector.placeInWater(swimmer);
		if (!shade.isOverDeepWater(from)) {
			return false;
		}
		Vec3 to = endOfTheWay(swimmer.getBbHeight(), shade);
		double half = swimmer.getBbWidth() / 2 - 0.01;
		for (int corner = 0; corner < 4; corner++) {
			Vec3 off = new Vec3(corner % 2 == 0 ? -half : half, 0, corner < 2 ? -half : half);
			if (!DeepWater.isWaterBetween(level, from.add(off), to.add(off))) {
				return false;
			}
		}
		OptionalDouble surface = DeepWater.openSurfaceOver(level, from);
		if (surface.isEmpty()) {
			return false;
		}
		Vec3 rim = TentaclePlace.rim(shade.beak(), side);
		int steps = (int) Math.ceil(from.distanceTo(to) / STEP) + 1;
		return IntStream.rangeClosed(0, steps).allMatch(step -> {
			Vec3 feet = from.lerp(to, (double) step / steps);
			Vec3 eyes = feet.with(Direction.Axis.Y,
					Math.min(feet.y + swimmer.getEyeHeight(), surface.getAsDouble() - 0.01));
			Vec3 beside = TentaclePlace.beside(feet, rim);
			return DeepWater.isClearBetween(level, eyes, new Vec3(beside.x, eyes.y, beside.z));
		});
	}

	/** Has it lie on them, or go for them, and tells them that it does. */
	private void hold(KrakenTentacleEntity tentacle) {
		boolean grips = state.phase() == Phase.GRIPPING;
		tentacle.growFrom(shade.id());
		tentacle.hold(swimmer, shade.beak(), side,
				grips ? 1 : (double) state.ticksInPhase() / (c.kraken().riseSeconds() * 20),
				grips ? KrakenTentacleEntity.State.GRIPPING : KrakenTentacleEntity.State.RISING);
		if (!partOfAnother || fromBeak() < OPENS_FROM) {
			shade.open(grips ? Math.clamp(1 - (fromBeak() - c.kraken().biteReach()) / OPENS_FROM, 0, 1) : 0);
		}
		tell(new SwimmerHoldPayload(true, endOfTheWay(height, shade), grips ? c.kraken().pullSpeed() : 0));
	}

	private void tell(SwimmerHoldPayload hold) {
		if (!hold.equals(told)) {
			told = hold;
			ServerPlayer p = present();
			if (p != null) {
				ServerPlayNetworking.send(p, hold);
			}
		}
	}

	/** The swimmer as they are now, as they are another entity once they have respawned. Null if they have left. */
	private @Nullable ServerPlayer present() {
		return level.getServer().getPlayerList().getPlayer(swimmer.getUUID());
	}

	@Override
	public void end() {
		if (!isOver()) {
			state = KrakenGrab.ended(End.LET_GO);
			finish();
			startGrace();
		}
	}

	private void finish() {
		if (tentacle != null) {
			tentacle.sink();
		}
		shade.open(0);
		if (!partOfAnother && !(state.end() == End.CUT && KrakenExposed.begin(level, shade, c))) {
			shade.sink();
		}
		tell(SwimmerHoldPayload.FREE);
	}

	/** Whether they were eaten, or died of anything else while it had to do with them, or slipped out of its hold. */
	boolean isNotToBeSpared() {
		return fled || isDead();
	}

	private boolean isDead() {
		return swimmer.isDeadOrDying();
	}

	/** They are not left alone for a while if they died: it may come again once they swim there again. */
	private void startGrace() {
		ServerPlayer p = present();
		if (p != null && isDead()) {
			KrakenDirector.endGrace(p);
		} else if (p != null && !fled) {
			KrakenDirector.startGrace(p, c);
		}
	}
}
