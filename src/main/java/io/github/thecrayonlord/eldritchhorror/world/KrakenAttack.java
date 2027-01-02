package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.End;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.Phase;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenTentacleEntity;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.net.BoatHoldPayload;
import io.github.thecrayonlord.eldritchhorror.sound.ModSounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.boat.AbstractChestBoat;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One encounter with the kraken, for one boat and those who jump out of it. {@link KrakenEncounter} says how it goes,
 * and this does it: it moves the shadow, raises the tentacles, holds the boat and breaks it. It is not saved. Its parts
 * go of themselves if it is lost, and nothing else of it is left in the world.
 */
public final class KrakenAttack implements KrakenVisit {
	private static final int TICKS_PER_SECOND = 20;
	/** Keeps rounding, and the little that a held boat shifts, from putting it out of reach. */
	private static final double REACH_TOLERANCE = 0.1;
	/** No two tentacles stand as near to each other as this. */
	private static final double TENTACLES_APART = 1;
	/** How far the sounds of it carry, in blocks. */
	private static final double SOUND_RANGE = 48;
	/** How often it is looked at who can see a tentacle, in ticks. */
	private static final int HORROR_INTERVAL = 10;

	private final ServerLevel level;
	private final AbstractBoat boat;
	private final HorrorConfig c;
	private final BoatTether tether;
	private final KrakenShade shade;
	private final List<Arm> arms = new ArrayList<>();
	private KrakenEncounter.State state = new KrakenEncounter.State(Phase.STIRRING, 0, 0, 0, End.NONE);
	private int ticks;
	/** Where the boat was when the tentacles rose round it. */
	private @Nullable Vec3 centre;
	/** Where the boat was after the last tick. */
	private Vec3 ringAt;
	/** How high the boat floated at first. A client could lift or sink it to where there seems to be no deep water. */
	private final double waterline;
	/** The share of its speed that the boat keeps, as of the last tick. */
	private double factor;

	/** The players in the boat after the last tick. */
	private Set<UUID> riders = new HashSet<>();
	/** Those who are left alone for a while once this is over. */
	private final Set<UUID> graced = new HashSet<>();
	/** Those whom something other than their own feet took out of the boat since the last tick. */
	private final Set<UUID> takenAway = new HashSet<>();
	private boolean boatTakenAway;
	private final KrakenJumpers jumpers;
	/** What the client of each player in the boat was last told, unless that is that the boat is free. */
	private final Map<UUID, Float> told = new HashMap<>();

	/** One tentacle, of which there may be nothing to see for a while as it goes from place to place. */
	private final class Arm {
		/** Where in the ring it rises if it can. */
		private final double angle;
		private @Nullable KrakenTentacleEntity tentacle;
		private int ticksHolding;
		/** For how long this tentacle has held the boat. Less than the other if it came up again after it had held a swimmer. */
		private int ticksUp;
		private boolean cut;
		/** The one whom it holds under water. It goes on counting towards the crush, or to jump would spare the boat. */
		private @Nullable SwimmerAttack swimmer;

		private Arm(double angle) {
			this.angle = angle;
		}

		private boolean isUp() {
			return tentacle != null && tentacle.isAlive() && tentacle.state() != KrakenTentacleEntity.State.SINKING;
		}

		private boolean holds() {
			return isUp() && tentacle.position().subtract(boat.position()).horizontalDistance()
					<= c.kraken().reach() + REACH_TOLERANCE;
		}

		/** On which side of the boat it stands, and so of the crown, in radians from the east to the south. */
		private double side() {
			Vec3 off = tentacle.position().subtract(shade.beak());
			return Math.atan2(off.z, off.x);
		}

		private double distanceTo(ServerPlayer p) {
			return tentacle.position().subtract(p.position()).horizontalDistance();
		}

		private boolean grips() {
			return ticksHolding >= (c.kraken().riseSeconds() + c.kraken().gripSeconds()) * TICKS_PER_SECOND
					&& ticksUp >= c.kraken().riseSeconds() * TICKS_PER_SECOND;
		}

		private void tick() {
			if (cut) {
				return;
			}
			if (tentacle != null && tentacle.isDeadOrDying()) {
				cut = true;
				ticksHolding = 0;
				return;
			}
			if (swimmer != null && !swimmer.isOver()) {
				if (holds()) {
					ticksHolding++;
					ticksUp++;
				}
				return;
			}
			if (tentacle != null && tentacle.isRemoved()) {
				tentacle = null;
			}
			if (swimmer != null && tentacle != null) {
				// It goes down, as it no longer has anyone. That does not loosen its grip on the boat.
				return;
			}
			if (tentacle == null) {
				rise();
			} else if (holds()) {
				ticksHolding++;
				ticksUp++;
				tentacle.tend(boat.position(), grips() ? KrakenTentacleEntity.State.GRIPPING
						: ticksUp >= c.kraken().riseSeconds() * TICKS_PER_SECOND ? KrakenTentacleEntity.State.SWAYING
						: KrakenTentacleEntity.State.RISING);
			} else {
				// Out of its reach. Once it is down, it comes up again nearer.
				ticksHolding = 0;
				tentacle.sink();
			}
		}

		/** Moves with the boat, so that it stands in the ring round where that comes to be held. Not onto land. */
		private void shift(Vec3 by) {
			if (!isUp() || swimmer != null) {
				return;
			}
			Vec3 to = tentacle.position().add(by.x, 0, by.z);
			if (DeepWater.surfaceNear(level, to.x, waterline, to.z).isPresent()) {
				tentacle.setPos(to);
			}
		}

		/** Comes up in the ring round the boat, in its own place or else in another. False if there is none. */
		private boolean rise() {
			Optional<Vec3> place = IntStream.range(0, c.kraken().tentacles())
					.mapToObj(i -> placeAt(angle + i * 2 * Math.PI / c.kraken().tentacles()))
					.flatMap(Optional::stream)
					.findFirst();
			if (place.isEmpty()) {
				return false;
			}
			tentacle = ModEntities.KRAKEN_TENTACLE.create(level, EntitySpawnReason.EVENT);
			if (tentacle == null) {
				return false;
			}
			tentacle.prepare(c);
			tentacle.growFrom(shade.id());
			tentacle.snapTo(place.get());
			tentacle.tend(boat.position(), KrakenTentacleEntity.State.RISING);
			ticksHolding = swimmer == null ? 0 : ticksHolding;
			ticksUp = 0;
			swimmer = null;
			level.addFreshEntity(tentacle);
			playRise(level, place.get());
			return true;
		}
	}

	KrakenAttack(ServerLevel level, AbstractBoat boat, HorrorConfig c) {
		this.level = level;
		this.boat = boat;
		this.c = c;
		this.tether = new BoatTether(boat);
		this.jumpers = new KrakenJumpers(level);
		this.shade = new KrakenShade(level, boat.getYRot(), playersAboard(), c);
		this.ringAt = boat.position();
		this.waterline = boat.getY();
		this.factor = KrakenEncounter.boatSpeedFactor(state.phase(), 0, c);
		lookWhoIsAboard();
	}

	public AbstractBoat boat() {
		return boat;
	}

	/** Those who jumped out of the boat and are held under water. */
	public List<SwimmerAttack> swimmers() {
		return jumpers.held();
	}

	@Override
	public ServerLevel level() {
		return level;
	}

	@Override
	public Vec3 place() {
		return boat.position();
	}

	@Override
	public KrakenShade shade() {
		return shade;
	}

	@Override
	public boolean isFor(ServerPlayer p) {
		return p.getVehicle() == boat || swimmers().stream().anyMatch(swimmer -> swimmer.isFor(p));
	}

	@Override
	public boolean holds(ServerPlayer p) {
		return jumpers.holds(p);
	}

	public KrakenEncounter.State state() {
		return state;
	}

	@Override
	public boolean isOver() {
		return isBoatDone() && swimmers().isEmpty();
	}

	private boolean isBoatDone() {
		return state.phase() == Phase.ENDED;
	}

	@Override
	public void onLeave(ServerPlayer p) {
		swimmers().forEach(swimmer -> swimmer.onLeave(p));
		if ((riders.contains(p.getUUID()) || graced.contains(p.getUUID()))
				&& !jumpers.notToBeSpared().contains(p.getUUID()) && !GauntDirector.isCarried(p)) {
			KrakenDirector.startGrace(p, c);
		}
	}

	@Override
	public void onTeleport(Entity entity) {
		swimmers().forEach(swimmer -> swimmer.onTeleport(entity));
		if (entity == boat) {
			boatTakenAway = true;
		} else if (entity.getVehicle() == boat) {
			takenAway.add(entity.getUUID());
		}
	}

	@Override
	public void onMoved(ServerPlayer p) {
		swimmers().forEach(swimmer -> swimmer.onMoved(p));
	}

	/** The boat itself is no danger to anyone, and is held again once the game goes on. */
	@Override
	public void onFrozen() {
		jumpers.end();
		if (isBoatDone()) {
			shade.sink();
		}
	}

	@Override
	public void tick() {
		if (level.getDifficulty() == Difficulty.PEACEFUL) {
			end();
			return;
		}
		boolean holdsSomeone = !swimmers().isEmpty();
		jumpers.tick();
		if (!isBoatDone()) {
			tickBoat();
		} else if (!swimmers().isEmpty()) {
			// The boat is gone, but the body stays for as long as it has someone at its beak.
			shade.stay();
		} else if (holdsSomeone && !(jumpers.lastWasCutFree() && KrakenExposed.begin(level, shade, c))) {
			shade.sink();
		}
		if (!isOver()) {
			shade.guard(p -> swimmers().stream().anyMatch(swimmer -> swimmer.isFor(p)));
		}
	}

	private void tickBoat() {
		boolean boatLost = lookWhoIsAboard() || boat.isRemoved() || boatTakenAway;
		if (!boatLost) {
			// First of all, so that nothing is judged by where a client only claims to have brought it.
			boolean runsOn = factor <= 0 && !tether.isFast();
			tether.apply(boat, factor);
			if (runsOn) {
				Vec3 by = boat.position().subtract(ringAt);
				arms.forEach(arm -> arm.shift(by));
			}
			ringAt = boat.position();
		}
		arms.forEach(Arm::tick);
		double off = centre == null ? 0 : boat.position().subtract(centre).horizontalDistance();
		int depth = state.phase() == Phase.STIRRING
				? DeepWater.depthBelow(level, boat.getX(), waterline, boat.getZ(), c.kraken().minDepth()) : 0;
		Phase before = state.phase();
		state = KrakenEncounter.next(state, !boatLost, !riders.isEmpty(),
				depth, (int) arms.stream().filter(arm -> !arm.cut).count(), holding(),
				(int) arms.stream().filter(arm -> arm.holds() && arm.grips()).count(), off, c);
		if (isBoatDone()) {
			graced.addAll(riders);
			finish();
			return;
		}
		shade.passUnder(boat.position(), state.phase(), state.ticksInPhase());
		if (before == Phase.STIRRING && state.phase() == Phase.RISING) {
			if (!raiseTentacles()) {
				// It had no way to come, so this is not counted as an encounter to be spared another for.
				graced.clear();
				state = escaped();
				finish();
				return;
			}
			graced.addAll(riders);
			// Someone may have got in since it set out.
			shade.life().comeFor(playersAboard());
		}
		takeThoseWhoJumped();
		factor = KrakenEncounter.boatSpeedFactor(state.phase(), holding(), c);
		if (holding() > 0) {
			riders.forEach(this::keepFromSeemingToFly);
		}
		tellRiders((float) factor);
		if (++ticks % HORROR_INTERVAL == 0) {
			markThoseWhoSee(level, arms.stream().filter(Arm::isUp).map(arm -> arm.tentacle), c);
		}
	}

	private int holding() {
		return (int) arms.stream().filter(Arm::holds).count();
	}

	@Override
	public void end() {
		jumpers.end();
		if (isBoatDone()) {
			shade.sink();
		} else {
			graced.addAll(riders);
			state = escaped();
			finish();
		}
	}

	private KrakenEncounter.State escaped() {
		return new KrakenEncounter.State(Phase.ENDED, 0, state.crush(), 0, End.ESCAPED);
	}

	/* Those in the boat */

	private List<ServerPlayer> playersAboard() {
		return boat.getPassengers().stream().filter(ServerPlayer.class::isInstance).map(ServerPlayer.class::cast)
				.filter(ServerPlayer::isAlive).toList();
	}

	/**
	 * Whether the last player in the boat is lost to it. One who only stepped out is not: the boat is still theirs.
	 * For one who is lost, this ends here, even if it goes on for others.
	 */
	private boolean lookWhoIsAboard() {
		Set<UUID> now = new HashSet<>();
		playersAboard().forEach(p -> now.add(p.getUUID()));
		List<UUID> lost = riders.stream()
				.filter(id -> !now.contains(id) && (boat.isRemoved() || isLost(id))).toList();
		graced.addAll(lost);
		forgetThoseCarriedOff();
		if (!boat.isRemoved()) {
			riders.stream().filter(id -> !now.contains(id) && !lost.contains(id)).forEach(jumpers::add);
		}
		riders = now;
		takenAway.clear();
		return now.isEmpty() && !lost.isEmpty();
	}

	/** It was not the kraken that they got the better of, so they are not left alone after this. */
	private void forgetThoseCarriedOff() {
		graced.removeIf(id -> {
			ServerPlayer p = player(id);
			return p != null && GauntDirector.isCarried(p);
		});
	}

	private boolean isLost(UUID id) {
		ServerPlayer p = player(id);
		return p == null || !p.isAlive() || p.level() != level || GauntDirector.isCarried(p)
				|| takenAway.contains(id);
	}

	/** As the player is now, as they are another entity once they have respawned. Null if they are not in the game. */
	private @Nullable ServerPlayer player(UUID id) {
		return level.getServer().getPlayerList().getPlayer(id);
	}

	/** Tells the client of each rider, if it does not know yet, and lets the clients of those who got out forget. */
	private void tellRiders(float factor) {
		for (UUID id : Set.copyOf(told.keySet())) {
			if (!riders.contains(id)) {
				tell(id, 1);
			}
		}
		riders.forEach(id -> tell(id, factor));
	}

	private void tell(UUID id, float factor) {
		if (told.getOrDefault(id, 1F) == factor) {
			return;
		}
		if (factor == 1) {
			told.remove(id);
		} else {
			told.put(id, factor);
		}
		ServerPlayer p = player(id);
		if (p != null) {
			ServerPlayNetworking.send(p, new BoatHoldPayload(boat.getId(), factor));
		}
	}

	/** A server that forbids flying throws out those who hang in the air for long, as a boat may that is held. */
	private void keepFromSeemingToFly(UUID id) {
		ServerPlayer p = player(id);
		if (p != null) {
			p.connection.resetFlyingTicks();
		}
	}

	static void markThoseWhoSee(ServerLevel level, Stream<KrakenTentacleEntity> risen, HorrorConfig c) {
		List<KrakenTentacleEntity> tentacles = risen.toList();
		for (ServerPlayer p : level.players()) {
			if (!p.isSpectator() && tentacles.stream().anyMatch(tentacle -> p.closerThan(tentacle, c.kraken().horrorDistance())
					&& p.hasLineOfSight(tentacle))) {
				SanityTicker.markSeeingHorror(p);
			}
		}
	}

	/* Those who jump out of it */

	private void takeThoseWhoJumped() {
		if (state.phase() == Phase.STIRRING || holding() == 0) {
			jumpers.forgetThoseWhoJumped();
		} else {
			jumpers.takeThoseInTheWater(this::take);
		}
	}

	/** By the nearest tentacle that holds nobody else. None if they are not in the water, or none can hold them. */
	private Optional<SwimmerAttack> take(ServerPlayer p) {
		if (DeepWater.openSurfaceOver(level, KrakenDirector.placeInWater(p)).isEmpty()) {
			return Optional.empty();
		}
		return arms.stream()
				.filter(arm -> arm.isUp() && arm.swimmer == null && arm.distanceTo(p) <= c.kraken().reach()
						&& SwimmerAttack.canTake(p, shade, arm.side()))
				.min(Comparator.comparingDouble(arm -> arm.distanceTo(p)))
				.map(arm -> arm.swimmer = new SwimmerAttack(p, arm.tentacle, shade, arm.side(), c));
	}

	/* The tentacles */

	/** False if there is no water for even one to rise in. Those that find none at first never come. */
	private boolean raiseTentacles() {
		centre = boat.position();
		double turn = level.getRandom().nextDouble() * 2 * Math.PI;
		for (int i = 0; i < c.kraken().tentacles(); i++) {
			double angle = turn + i * 2 * Math.PI / c.kraken().tentacles();
			if (placeAt(angle).isPresent()) {
				Arm arm = new Arm(angle);
				if (arm.rise()) {
					arms.add(arm);
				}
			}
		}
		return !arms.isEmpty();
	}

	/** Where in the ring round the boat a tentacle can come up. Empty if there is no water, or another tentacle. */
	private Optional<Vec3> placeAt(double angle) {
		double x = boat.getX() + Math.cos(angle) * c.kraken().ringRadius();
		double z = boat.getZ() + Math.sin(angle) * c.kraken().ringRadius();
		OptionalDouble surface = DeepWater.surfaceNear(level, x, waterline, z);
		if (surface.isEmpty()) {
			return Optional.empty();
		}
		Vec3 place = new Vec3(x, surface.getAsDouble(), z);
		boolean taken = arms.stream().anyMatch(arm -> arm.tentacle != null && !arm.tentacle.isRemoved()
				&& arm.tentacle.position().closerThan(place, TENTACLES_APART));
		return taken || !level.isPositionEntityTicking(BlockPos.containing(place)) ? Optional.empty() : Optional.of(place);
	}

	/* The end */

	private void finish() {
		if (state.end() == End.CRUSHED) {
			crush();
		}
		for (Arm arm : arms) {
			if (arm.tentacle != null && (arm.swimmer == null || arm.swimmer.isOver())) {
				arm.tentacle.sink();
			}
		}
		if (swimmers().isEmpty() && !(state.end() == End.ALL_CUT && KrakenExposed.begin(level, shade, c))) {
			shade.sink();
		}
		graced.removeAll(jumpers.notToBeSpared());
		forgetThoseCarriedOff();
		Set.copyOf(told.keySet()).forEach(id -> tell(id, 1));
		for (UUID id : graced) {
			ServerPlayer p = player(id);
			if (p != null) {
				KrakenDirector.startGrace(p, c);
			}
		}
	}

	/** Breaks the boat, and leaves all that was in it at the surface. There is no boat to pick up again. */
	private void crush() {
		// While it is still there, as the riders would otherwise end up where they sat, under the surface.
		boat.ejectPassengers();
		if (boat instanceof AbstractChestBoat chest) {
			// The game itself does this only if its rules let entities drop items, and would lose the contents if not.
			Containers.dropContents(level, boat, chest);
		}
		playCrush(level, boat.position());
		boat.kill(level);
	}

	/* Sounds */

	/** The low rumble of the kraken passing under its prey. */
	static void playRumble(ServerLevel level, Vec3 place) {
		ModSounds.playAround(level, ModSounds.KRAKEN_RUMBLE, SoundSource.HOSTILE, place, SOUND_RANGE);
	}

	/** The rush of water as a tentacle rises. */
	static void playRise(ServerLevel level, Vec3 place) {
		ModSounds.playAround(level, ModSounds.KRAKEN_RISE, SoundSource.HOSTILE, place, SOUND_RANGE);
	}

	/** The boat giving way. */
	private static void playCrush(ServerLevel level, Vec3 place) {
		ModSounds.playAround(level, ModSounds.KRAKEN_CRUSH, SoundSource.HOSTILE, place, SOUND_RANGE);
	}
}
