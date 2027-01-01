package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.End;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.Phase;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenShadowEntity;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenTentacleEntity;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.net.BoatHoldPayload;
import io.github.thecrayonlord.eldritchhorror.sound.ModSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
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
 * One encounter with the kraken, for one boat. {@link KrakenEncounter} says how it goes, and this does it: it
 * moves the shadow, raises the tentacles, holds the boat and breaks it. It is not saved. Its parts go of
 * themselves if it is lost, and nothing else of it is left in the world.
 */
public final class KrakenAttack {
	private static final int TICKS_PER_SECOND = 20;
	/** How far to each side of the boat the shadow is seen to pass. */
	private static final double SHADOW_SWEEP = 12;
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
	/** The way the boat points at first, along which the shadow passes. */
	private final Vec3 heading;
	private final List<Arm> arms = new ArrayList<>();
	private KrakenEncounter.State state = new KrakenEncounter.State(Phase.STIRRING, 0, 0, 0, End.NONE);
	private int ticks;
	private @Nullable KrakenShadowEntity shadow;
	/** Where the boat was when the tentacles rose round it. */
	private @Nullable Vec3 centre;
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
	/** What the client of each player in the boat was last told, unless that is that the boat is free. */
	private final Map<UUID, Float> told = new HashMap<>();

	/** One tentacle, of which there may be nothing to see for a while as it goes from place to place. */
	private final class Arm {
		/** Where in the ring it rises if it can. */
		private final double angle;
		private @Nullable KrakenTentacleEntity tentacle;
		private int ticksHolding;
		private boolean cut;

		private Arm(double angle) {
			this.angle = angle;
		}

		private boolean isUp() {
			return tentacle != null && tentacle.isAlive() && tentacle.state() != KrakenTentacleEntity.State.SINKING;
		}

		private boolean holds() {
			return isUp() && tentacle.position().subtract(boat.position()).horizontalDistance()
					<= c.krakenReach() + REACH_TOLERANCE;
		}

		private boolean grips() {
			return ticksHolding >= (c.krakenRiseSeconds() + c.krakenGripSeconds()) * TICKS_PER_SECOND;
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
			if (tentacle != null && tentacle.isRemoved()) {
				tentacle = null;
			}
			if (tentacle == null) {
				rise();
			} else if (holds()) {
				ticksHolding++;
				tentacle.tend(boat.position(), grips() ? KrakenTentacleEntity.State.GRIPPING
						: ticksHolding >= c.krakenRiseSeconds() * TICKS_PER_SECOND ? KrakenTentacleEntity.State.SWAYING
						: KrakenTentacleEntity.State.RISING);
			} else {
				// Out of its reach. Once it is down, it comes up again nearer.
				ticksHolding = 0;
				tentacle.sink();
			}
		}

		/** Comes up in the ring round the boat, in its own place or else in another. False if there is none. */
		private boolean rise() {
			Optional<Vec3> place = IntStream.range(0, c.krakenTentacles())
					.mapToObj(i -> placeAt(angle + i * 2 * Math.PI / c.krakenTentacles()))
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
			tentacle.snapTo(place.get());
			tentacle.tend(boat.position(), KrakenTentacleEntity.State.RISING);
			ticksHolding = 0;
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
		this.heading = Vec3.directionFromRotation(0, boat.getYRot());
		this.waterline = boat.getY();
		this.factor = KrakenEncounter.boatSpeedFactor(state.phase(), 0, c);
		lookWhoIsAboard();
	}

	public AbstractBoat boat() {
		return boat;
	}

	ServerLevel level() {
		return level;
	}

	public KrakenEncounter.State state() {
		return state;
	}

	boolean isOver() {
		return state.phase() == Phase.ENDED;
	}

	/** To be called as a player leaves the game, before they are saved. */
	void onLeave(ServerPlayer p) {
		if (riders.contains(p.getUUID()) || graced.contains(p.getUUID())) {
			KrakenDirector.startGrace(p, c);
		}
	}

	/** To be called as an operator teleports something, before it moves. */
	void onTeleport(Entity entity) {
		if (entity == boat) {
			boatTakenAway = true;
		} else if (entity.getVehicle() == boat) {
			takenAway.add(entity.getUUID());
		}
	}

	/** To be called every tick, once the boat has moved. */
	void tick() {
		if (level.getDifficulty() == Difficulty.PEACEFUL) {
			end();
			return;
		}
		boolean boatLost = lookWhoIsAboard() || boat.isRemoved() || boatTakenAway;
		if (!boatLost) {
			// First of all, so that nothing is judged by where a client only claims to have brought it.
			tether.apply(boat, factor);
		}
		arms.forEach(Arm::tick);
		double off = centre == null ? 0 : boat.position().subtract(centre).horizontalDistance();
		int depth = state.phase() == Phase.STIRRING
				? DeepWater.depthBelow(level, boat.getX(), waterline, boat.getZ(), c.krakenMinDepth()) : 0;
		Phase before = state.phase();
		state = KrakenEncounter.next(state, !boatLost, !riders.isEmpty(),
				depth, (int) arms.stream().filter(arm -> !arm.cut).count(), holding(),
				(int) arms.stream().filter(arm -> arm.holds() && arm.grips()).count(), off, c);
		if (isOver()) {
			graced.addAll(riders);
			finish();
			return;
		}
		if (before == Phase.STIRRING && state.phase() == Phase.RISING) {
			if (!raiseTentacles()) {
				// It had no way to come, so this is not counted as an encounter to be spared another for.
				graced.clear();
				state = escaped();
				finish();
				return;
			}
			graced.addAll(riders);
		}
		moveShadow();
		factor = KrakenEncounter.boatSpeedFactor(state.phase(), holding(), c);
		tellRiders((float) factor);
		if (++ticks % HORROR_INTERVAL == 0) {
			markThoseWhoSeeIt();
		}
	}

	private int holding() {
		return (int) arms.stream().filter(Arm::holds).count();
	}

	/** Ends it at once, as if the boat had got away. */
	void end() {
		if (!isOver()) {
			graced.addAll(riders);
			state = escaped();
			finish();
		}
	}

	private KrakenEncounter.State escaped() {
		return new KrakenEncounter.State(Phase.ENDED, 0, state.crush(), 0, End.ESCAPED);
	}

	/* Those in the boat */

	/**
	 * Whether the last player in the boat is lost to it. One who only stepped out is not: the boat is still theirs.
	 * For one who is lost, this ends here, even if it goes on for others.
	 */
	private boolean lookWhoIsAboard() {
		Set<UUID> now = new HashSet<>();
		for (var passenger : boat.getPassengers()) {
			if (passenger instanceof ServerPlayer p && p.isAlive()) {
				now.add(p.getUUID());
			}
		}
		List<UUID> lost = riders.stream()
				.filter(id -> !now.contains(id) && (boat.isRemoved() || isLost(id))).toList();
		graced.addAll(lost);
		riders = now;
		takenAway.clear();
		return now.isEmpty() && !lost.isEmpty();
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

	private void markThoseWhoSeeIt() {
		for (ServerPlayer p : level.players()) {
			if (!p.isSpectator() && arms.stream().anyMatch(arm -> arm.isUp()
					&& p.closerThan(arm.tentacle, c.krakenHorrorDistance()) && p.hasLineOfSight(arm.tentacle))) {
				SanityTicker.markSeeingHorror(p);
			}
		}
	}

	/* The shadow */

	private void moveShadow() {
		int depth = DeepWater.depthBelow(level, boat.getX(), boat.getY(), boat.getZ(), c.krakenShadowDepth());
		// From one side to the other while it stirs. Then it stays below.
		double along = state.phase() == Phase.STIRRING
				? 2.0 * state.ticksInPhase() / (c.krakenStirSeconds() * TICKS_PER_SECOND) - 1 : 0;
		Vec3 place = boat.position().add(heading.scale(along * SHADOW_SWEEP)).add(0, -depth, 0);
		if (shadow == null && state.phase() == Phase.STIRRING && level.isPositionEntityTicking(BlockPos.containing(place))) {
			shadow = ModEntities.KRAKEN_SHADOW.create(level, EntitySpawnReason.EVENT);
			if (shadow != null) {
				shadow.snapTo(place, boat.getYRot(), 0);
				level.addFreshEntity(shadow);
				playRumble(level, place);
			}
		}
		if (shadow != null) {
			shadow.glideTo(place);
		}
	}

	/* The tentacles */

	/** False if there is no water for even one to rise in. Those that find none at first never come. */
	private boolean raiseTentacles() {
		centre = boat.position();
		double turn = level.getRandom().nextDouble() * 2 * Math.PI;
		for (int i = 0; i < c.krakenTentacles(); i++) {
			double angle = turn + i * 2 * Math.PI / c.krakenTentacles();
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
		double x = boat.getX() + Math.cos(angle) * c.krakenRingRadius();
		double z = boat.getZ() + Math.sin(angle) * c.krakenRingRadius();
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
			if (arm.tentacle != null) {
				arm.tentacle.sink();
			}
		}
		if (shadow != null) {
			shadow.sink();
		}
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

	/** The low rumble of the kraken passing under the boat. */
	private static void playRumble(ServerLevel level, Vec3 place) {
		ModSounds.playAround(level, ModSounds.KRAKEN_RUMBLE, SoundSource.HOSTILE, place, SOUND_RANGE);
	}

	/** The rush of water as a tentacle rises. */
	private static void playRise(ServerLevel level, Vec3 place) {
		ModSounds.playAround(level, ModSounds.KRAKEN_RISE, SoundSource.HOSTILE, place, SOUND_RANGE);
	}

	/** The boat giving way. */
	private static void playCrush(ServerLevel level, Vec3 place) {
		ModSounds.playAround(level, ModSounds.KRAKEN_CRUSH, SoundSource.HOSTILE, place, SOUND_RANGE);
	}
}
