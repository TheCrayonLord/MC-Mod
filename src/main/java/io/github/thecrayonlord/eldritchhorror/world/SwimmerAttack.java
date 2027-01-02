package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.Phase;
import io.github.thecrayonlord.eldritchhorror.core.KrakenGrab;
import io.github.thecrayonlord.eldritchhorror.core.KrakenGrab.End;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenTentacleEntity;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.net.SwimmerHoldPayload;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The kraken's taking one swimmer. {@link KrakenGrab} says how it goes, and this does it: it moves the shadow, raises
 * one tentacle beside them, pulls them down with it and holds them there. It does them no harm itself, but they have
 * only the air that they have. It is not saved, and its parts go of themselves if it is lost.
 *
 * <p>One who jumps out of a boat that is held is taken by a tentacle of that encounter, without a warning. Then this is
 * a part of that encounter.
 */
public final class SwimmerAttack implements KrakenVisit {
	/** How often it is looked at who can see the tentacle, in ticks. */
	private static final int HORROR_INTERVAL = 10;
	/** In how many places round the swimmer it may rise. */
	private static final int PLACES = 8;
	/** How far above a swimmer's feet the water line of the tentacle is that holds them: as it is at the surface. */
	private static final double LINE_ABOVE_FEET = 1.2;
	/** Its end is laid on the near side of a boat. To lie on a player it must come this much nearer. */
	private static final double NEARER_THAN_A_BOAT = 0.5;

	private final ServerLevel level;
	private final ServerPlayer swimmer;
	private final HorrorConfig c;
	/** Null for one who was warned already. */
	private final @Nullable KrakenShade shade;
	private KrakenGrab.State state;
	private double surface;
	private @Nullable KrakenTentacleEntity tentacle;
	private @Nullable SwimmerTether tether;
	private boolean moved;
	private SwimmerHoldPayload told = SwimmerHoldPayload.FREE;
	private int ticks;

	/** Comes for a swimmer, with a warning. */
	SwimmerAttack(ServerPlayer swimmer, HorrorConfig c) {
		this.level = swimmer.level();
		this.swimmer = swimmer;
		this.c = c;
		this.shade = new KrakenShade(level, swimmer.getYRot(), c);
		this.state = KrakenGrab.at(Phase.STIRRING);
	}

	/** Takes a swimmer at once with a tentacle that is up, or on its way. */
	SwimmerAttack(ServerPlayer swimmer, double surface, KrakenTentacleEntity tentacle, HorrorConfig c) {
		this.level = swimmer.level();
		this.swimmer = swimmer;
		this.c = c;
		this.shade = null;
		this.surface = surface;
		this.tentacle = tentacle;
		this.tether = new SwimmerTether(swimmer, surface, c);
		this.state = KrakenGrab.at(
				tentacle.state() == KrakenTentacleEntity.State.RISING ? Phase.RISING : Phase.GRIPPING);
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
	public boolean isFor(ServerPlayer p) {
		return p == swimmer;
	}

	@Override
	public boolean isOver() {
		return state.phase() == Phase.ENDED;
	}

	@Override
	public void onLeave(ServerPlayer p) {
		if (p == swimmer) {
			KrakenDirector.startGrace(p, c);
		}
	}

	/** The server moves players who are teleported, so {@link #onMoved} hears of it. */
	@Override
	public void onTeleport(Entity entity) {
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
		boolean there = isThere();
		if (there && tether != null) {
			// First of all, so that nothing is judged by where a client only claims to have brought them.
			tether.apply(swimmer, state.phase() == Phase.GRIPPING);
			there = tether.isInWater();
		}
		boolean cut = tentacle != null && tentacle.isDeadOrDying();
		if (tentacle != null && !cut && tentacle.isRemoved()) {
			end();
			return;
		}
		Phase before = state.phase();
		state = KrakenGrab.next(state, there, before == Phase.STIRRING && there
				&& KrakenDirector.isSwimmingOnItsWaters(swimmer, c), cut, swimmer.getAirSupply() <= 0, c);
		if (isOver()) {
			finish();
			startGrace();
			return;
		}
		if (before == Phase.STIRRING && state.phase() == Phase.RISING && !rise()) {
			// It had no way to come, so this is not counted as an encounter to be spared another for.
			state = KrakenGrab.ended(End.LET_GO);
			finish();
			return;
		}
		if (shade != null) {
			shade.passUnder(swimmer.position(), state.phase(), state.ticksInPhase());
		}
		if (tentacle != null && tether != null) {
			hold(tentacle);
			tell(tether.hold());
			if (++ticks % HORROR_INTERVAL == 0) {
				KrakenAttack.markThoseWhoSee(level, Stream.of(tentacle), c);
			}
		}
	}

	/** In a boat, or on anything else, they are out of the water. */
	private boolean isThere() {
		return !moved && swimmer.isAlive() && !swimmer.isRemoved() && swimmer.level() == level && !swimmer.isPassenger()
				&& !swimmer.isCreative() && !swimmer.isSpectator();
	}

	/** Comes up beside them, where it can go down with them. False if there is nowhere to come up. */
	private boolean rise() {
		OptionalDouble over = DeepWater.openSurfaceOver(level, swimmer.position());
		if (over.isEmpty()) {
			return false;
		}
		surface = over.getAsDouble();
		tether = new SwimmerTether(swimmer, surface, c);
		Vec3 end = tether.end();
		double turn = level.getRandom().nextDouble() * 2 * Math.PI;
		Optional<Vec3> place = IntStream.range(0, PLACES).mapToObj(i -> placeAt(turn + i * 2 * Math.PI / PLACES))
				.flatMap(Optional::stream)
				.filter(at -> canHold(swimmer, end, surface, at, c))
				.findFirst();
		tentacle = place.isEmpty() ? null : ModEntities.KRAKEN_TENTACLE.create(level, EntitySpawnReason.EVENT);
		if (tentacle == null) {
			return false;
		}
		tentacle.prepare(c);
		tentacle.snapTo(place.get());
		hold(tentacle);
		level.addFreshEntity(tentacle);
		KrakenAttack.playRise(level, tentacle.position());
		return true;
	}

	private Optional<Vec3> placeAt(double angle) {
		double x = swimmer.getX() + Math.cos(angle) * c.krakenRingRadius();
		double z = swimmer.getZ() + Math.sin(angle) * c.krakenRingRadius();
		OptionalDouble top = DeepWater.surfaceNear(level, x, surface - 0.01, z);
		return top.isEmpty() || !level.isPositionEntityTicking(BlockPos.containing(x, top.getAsDouble(), z))
				? Optional.empty() : Optional.of(new Vec3(x, top.getAsDouble(), z));
	}

	/** Whether a tentacle that is up here could take this swimmer, and be struck by them once it has pulled them down. */
	static boolean canTake(ServerPlayer swimmer, double surface, Vec3 tentacle, HorrorConfig c) {
		return canHold(swimmer, new SwimmerTether(swimmer, surface, c).end(), surface, tentacle, c);
	}

	/**
	 * Whether there is clear water from the surface down to where a tentacle from here would hold them, and from there to
	 * their eyes. So it never stands in rock, or behind it.
	 */
	private static boolean canHold(ServerPlayer swimmer, Vec3 end, double surface, Vec3 from, HorrorConfig c) {
		Vec3 foot = from.add(nearer(end, from, c)).with(Direction.Axis.Y, Math.min(surface, end.y + LINE_ABOVE_FEET));
		Vec3 eyes = end.add(0, swimmer.getEyeHeight(), 0);
		ServerLevel level = swimmer.level();
		return DeepWater.isWaterBetween(level, foot.with(Direction.Axis.Y, surface - 0.01), foot.subtract(0, 0.01, 0))
				&& DeepWater.isWaterBetween(level, eyes.with(Direction.Axis.Y, Math.min(eyes.y, surface - 0.01)),
						foot.with(Direction.Axis.Y, Math.min(eyes.y, surface - 0.01)));
	}

	/** How far a tentacle here has to come, to stand as near to the swimmer as it would have risen. */
	private static Vec3 nearer(Vec3 swimmer, Vec3 tentacle, HorrorConfig c) {
		Vec3 way = swimmer.subtract(tentacle).multiply(1, 0, 1);
		return way.normalize().scale(Math.max(0, way.length() - c.krakenRingRadius()));
	}

	/** Has it go down with them, lie on them, and come as near as it would have risen, so that they can strike it. */
	private void hold(KrakenTentacleEntity tentacle) {
		double line = Math.min(surface, swimmer.getY() + LINE_ABOVE_FEET);
		Vec3 away = swimmer.position().subtract(tentacle.position()).multiply(1, 0, 1).normalize();
		Vec3 nearer = nearer(swimmer.position(), tentacle.position(), c);
		nearer = nearer.scale(Math.min(1, c.krakenPullSpeed() / Math.max(nearer.length(), 1e-9)));
		tentacle.stand(swimmer, new Vec3(tentacle.getX() + nearer.x, line, tentacle.getZ() + nearer.z), surface);
		tentacle.tend(swimmer.position().add(away.scale(NEARER_THAN_A_BOAT)), state.phase() == Phase.GRIPPING
				? KrakenTentacleEntity.State.GRIPPING : KrakenTentacleEntity.State.RISING);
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
		if (shade != null) {
			shade.sink();
		}
		tell(SwimmerHoldPayload.FREE);
	}

	private void startGrace() {
		ServerPlayer p = present();
		if (p != null) {
			KrakenDirector.startGrace(p, c);
		}
	}
}
