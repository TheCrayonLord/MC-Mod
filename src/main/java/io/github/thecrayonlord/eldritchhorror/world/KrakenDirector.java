package io.github.thecrayonlord.eldritchhorror.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenRules;
import io.github.thecrayonlord.eldritchhorror.core.KrakenWounds;
import io.github.thecrayonlord.eldritchhorror.entity.NightGauntEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Decides when the kraken comes for the boat that a player is in, or for a player who swims, and keeps the encounters
 * that are going on.
 *
 * <p>The time until a player's next encounter is saved with them, in a boat and swimming each by itself, and so is the
 * time for which they are left alone after one, and the wounds that they gave it. The encounters themselves are not.
 */
public final class KrakenDirector {
	private static final int TICKS_PER_SECOND = 20;

	/** Ticks until the player's next encounter. Absent until it is first needed. */
	private static final AttachmentType<Integer> COUNTDOWN = AttachmentRegistry.create(
			EldritchHorror.id("kraken_countdown"), builder -> builder.persistent(Codec.INT).copyOnDeath());

	/** Ticks of swimming until it next comes for the player. Absent until it is first needed. */
	private static final AttachmentType<Integer> SWIM_COUNTDOWN = AttachmentRegistry.create(
			EldritchHorror.id("kraken_swim_countdown"), builder -> builder.persistent(Codec.INT).copyOnDeath());

	/** What was left over of a tick at the last one that it came nearer, as it looks for divers more slowly. Not saved. */
	private static final AttachmentType<Double> PART_OF_A_TICK = AttachmentRegistry.create(
			EldritchHorror.id("kraken_part_of_a_tick"));

	/** Ticks for which the player is still left alone. Absent if they are not. */
	private static final AttachmentType<Integer> GRACE = AttachmentRegistry.create(
			EldritchHorror.id("kraken_grace"), builder -> builder.persistent(Codec.INT).copyOnDeath());

	/** The time of the game until which none comes for the player, as they were there when one was killed. Absent if not. */
	private static final AttachmentType<Long> QUIET_UNTIL = AttachmentRegistry.create(
			EldritchHorror.id("kraken_quiet_until"), builder -> builder.persistent(Codec.LONG).copyOnDeath());

	/** What is left of what this player did to it. Absent if nothing. */
	private static final AttachmentType<Wounds> WOUNDS = AttachmentRegistry.create(
			EldritchHorror.id("kraken_wounds"), builder -> builder.persistent(Wounds.CODEC).copyOnDeath());

	/** Those who struck one that was killed after they had left. Kept with the overworld until they are back. */
	private static final AttachmentType<Set<UUID>> KILLED_IN_ABSENCE = AttachmentRegistry.create(
			EldritchHorror.id("kraken_killed_in_absence"), builder -> builder.persistent(UUIDUtil.CODEC_SET));

	/** The encounters in a dimension. Kept with it, so they go when it does. */
	private static final AttachmentType<List<KrakenVisit>> VISITS = AttachmentRegistry.create(
			EldritchHorror.id("kraken_visits"));

	/** Who is being put beside what they rode just now. Only the thread of the server has to do with it. */
	private static @Nullable ServerPlayer gettingOff;

	private KrakenDirector() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(KrakenDirector::tickAll);
		// After the boats have moved, and before the game takes note of where each rider's vehicle is.
		ServerTickEvents.END_LEVEL_TICK.register(KrakenDirector::tickLevel);
		ServerPlayerEvents.JOIN.register(KrakenDirector::forgetHarmIfKilledInAbsence);
		// Before they are saved. By the time the encounter is seen to have lost them, they have gone.
		ServerPlayerEvents.LEAVE.register(p -> visits(p.level()).forEach(visit -> visit.onLeave(p)));
	}

	/** To be called every tick, also while the game is frozen. */
	public static void tickLevel(ServerLevel level) {
		if (level.tickRateManager().runsNormally()) {
			tickAttacks(level);
		} else {
			visits(level).forEach(KrakenVisit::onFrozen);
			forgetThoseOver(level);
		}
	}

	private static void tickAll(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			tick(player);
		}
	}

	/* The countdown */

	/**
	 * Brings the player's next encounter one tick nearer, if the kraken could come for them now, or less than that if they
	 * are far down. Not while an operator has the game frozen.
	 */
	public static void tick(ServerPlayer p) {
		if (!p.level().tickRateManager().runsNormally()) {
			return;
		}
		HorrorConfig c = EldritchHorror.config();
		tickGrace(p);
		if (mayCome(p, c)) {
			if (WardingFloats.isGuarded(p, c)) {
				return;
			}
			int left = ticksUntilNext(p) - 1;
			if (left <= 0) {
				begin(p, c);
				left = untilNext(p.getRandom(), c);
			}
			setTicksUntilNext(p, left);
		} else if (mayTake(p, isSpared(p), c) && !WardingFloats.isGuarded(p, c)) {
			double passed = p.getAttachedOrElse(PART_OF_A_TICK, 0.0) + searchRate(p, c);
			p.setAttached(PART_OF_A_TICK, passed - (int) passed);
			int left = ticksUntilTaken(p) - (int) passed;
			if (left <= 0) {
				beginForSwimmer(p, c);
				left = untilTaken(p.getRandom(), c);
			}
			setTicksUntilTaken(p, left);
		}
	}

	/** The ticks afloat until the player's next encounter. Draws them if nothing is saved for this player. */
	public static int ticksUntilNext(ServerPlayer p) {
		return p.getAttachedOrCreate(COUNTDOWN, () -> untilNext(p.getRandom(), EldritchHorror.config()));
	}

	public static void setTicksUntilNext(ServerPlayer p, int ticks) {
		p.setAttached(COUNTDOWN, ticks);
	}

	private static int untilNext(RandomSource random, HorrorConfig c) {
		return random.nextIntBetweenInclusive(c.kraken().minSeconds() * TICKS_PER_SECOND,
				c.kraken().maxSeconds() * TICKS_PER_SECOND);
	}

	/** The ticks of swimming at the surface until it next comes for the player. Draws them if nothing is saved for this player. */
	public static int ticksUntilTaken(ServerPlayer p) {
		return p.getAttachedOrCreate(SWIM_COUNTDOWN, () -> untilTaken(p.getRandom(), EldritchHorror.config()));
	}

	public static void setTicksUntilTaken(ServerPlayer p, int ticks) {
		p.setAttached(SWIM_COUNTDOWN, ticks);
	}

	private static double searchRate(ServerPlayer p, HorrorConfig c) {
		double surface = DeepWater.openSurfaceOver(p.level(), placeInWater(p)).orElse(p.getEyeY());
		return KrakenRules.searchRate(surface - p.getEyeY(), c);
	}

	private static int untilTaken(RandomSource random, HorrorConfig c) {
		return random.nextIntBetweenInclusive(c.kraken().swimMinSeconds() * TICKS_PER_SECOND,
				c.kraken().swimMaxSeconds() * TICKS_PER_SECOND);
	}

	/* The grace after an encounter */

	/** For how many more ticks the player is left alone after an encounter. 0 if they are not. */
	public static int graceLeft(ServerPlayer p) {
		return p.getAttachedOrElse(GRACE, 0);
	}

	/** Has none come for the player for a while. */
	public static void startGrace(ServerPlayer p, HorrorConfig c) {
		if (c.kraken().graceSeconds() > 0) {
			p.setAttached(GRACE, c.kraken().graceSeconds() * TICKS_PER_SECOND);
		}
	}

	static void endGrace(ServerPlayer p) {
		p.removeAttached(GRACE);
	}

	private static void tickGrace(ServerPlayer p) {
		Integer left = p.getAttached(GRACE);
		if (left != null) {
			p.setAttached(GRACE, left > 1 ? left - 1 : null);
		}
	}

	/* The quiet after a kill */

	/** For how many more ticks no kraken comes for the player, as they were there when one was killed. 0 if they were not. */
	public static long quietLeft(ServerPlayer p) {
		Long until = p.getAttached(QUIET_UNTIL);
		return until == null ? 0 : Math.max(0, until - p.level().getGameTime());
	}

	public static void setQuiet(ServerPlayer p, long ticks) {
		if (ticks > 0) {
			p.setAttached(QUIET_UNTIL, p.level().getGameTime() + ticks);
		} else {
			p.removeAttached(QUIET_UNTIL);
		}
	}

	/** Whether it leaves the player alone for now, whoever and wherever they are. */
	static boolean isSpared(ServerPlayer p) {
		return graceLeft(p) > 0 || quietLeft(p) > 0;
	}

	/* Its wounds */

	/** The harm that a player has done to it and that it still had at this time of the game. */
	private record Wounds(double harm, long since) {
		private static final Codec<Wounds> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.DOUBLE.fieldOf("harm").forGetter(Wounds::harm),
				Codec.LONG.fieldOf("since").forGetter(Wounds::since)
		).apply(instance, Wounds::new));
	}

	/** How much of what this player did to it has not healed yet at this time of the game. */
	static double harmOwed(ServerPlayer p, long now, HorrorConfig c) {
		Wounds wounds = p.getAttached(WOUNDS);
		return wounds == null ? 0 : KrakenWounds.left(wounds.harm(), now - wounds.since(), c);
	}

	/** From now on it has this much harm from the player, and heals. */
	static void setHarm(ServerPlayer p, double harm) {
		p.setAttached(WOUNDS, harm > 0 ? new Wounds(harm, p.level().getGameTime()) : null);
	}

	static void forgetHarm(ServerPlayer p) {
		p.removeAttached(WOUNDS);
	}

	/** The same for one who may have left. Then it is done once they are back, as until then what is saved of them stays. */
	static void forgetHarm(MinecraftServer server, UUID id) {
		ServerPlayer p = server.getPlayerList().getPlayer(id);
		if (p != null) {
			forgetHarm(p);
			return;
		}
		Set<UUID> gone = new HashSet<>(server.overworld().getAttachedOrElse(KILLED_IN_ABSENCE, Set.of()));
		gone.add(id);
		server.overworld().setAttached(KILLED_IN_ABSENCE, Set.copyOf(gone));
	}

	private static void forgetHarmIfKilledInAbsence(ServerPlayer p) {
		ServerLevel overworld = p.level().getServer().overworld();
		Set<UUID> gone = new HashSet<>(overworld.getAttachedOrElse(KILLED_IN_ABSENCE, Set.of()));
		if (gone.remove(p.getUUID())) {
			forgetHarm(p);
			overworld.setAttached(KILLED_IN_ABSENCE, gone.isEmpty() ? null : Set.copyOf(gone));
		}
	}

	/** The health with which it would come for this player now. */
	public static Health healthOfNext(ServerPlayer p) {
		HorrorConfig c = EldritchHorror.config();
		return new Health(Mth.ceil(KrakenWounds.healthWith(harmOwed(p, p.level().getGameTime(), c), c)), c.krakenFight().health());
	}

	/* Whom it comes for */

	private static boolean mayCome(ServerPlayer p, HorrorConfig c) {
		return p.isAlive() && mayCome(p, isSpared(p), p.isCreative() || p.isSpectator(), c);
	}

	private static boolean mayCome(ServerPlayer p, boolean inGrace, boolean creativeOrSpectator, HorrorConfig c) {
		// Asked every tick for everyone, so the encounters are looked at only for those in a boat.
		return p.getVehicle() instanceof AbstractBoat boat && mayCome(p, inGrace, nearest(p.level(), boat.position(), c)
				.isPresent(), creativeOrSpectator, p.level().getDifficulty() == Difficulty.PEACEFUL, c);
	}

	private static boolean mayCome(ServerPlayer p, boolean inGrace, boolean encounterNear, boolean creativeOrSpectator,
			boolean peaceful, HorrorConfig c) {
		ServerLevel level = p.level();
		return p.getVehicle() instanceof AbstractBoat boat && !boat.isRemoved() && KrakenRules.mayCome(true,
				level.dimension() == Level.OVERWORLD,
				DeepWater.isOcean(level, boat.blockPosition()),
				DeepWater.depthBelow(level, boat.getX(), boat.getY(), boat.getZ(), c.kraken().minDepth()),
				inGrace, encounterNear, creativeOrSpectator, peaceful, c);
	}

	private static boolean mayTake(ServerPlayer p, boolean inGrace, HorrorConfig c) {
		// Asked every tick for everyone, so what takes longest to find out comes last.
		return !inGrace && !isAboard(p) && isInWater(p) && p.isAlive()
				&& mayTake(p, nearest(p.level(), p.position(), c).isPresent(), p.isCreative() || p.isSpectator(),
						p.level().getDifficulty() == Difficulty.PEACEFUL, c);
	}

	private static boolean mayTake(ServerPlayer p, boolean encounterNear, boolean creativeOrSpectator,
			boolean peaceful, HorrorConfig c) {
		ServerLevel level = p.level();
		OptionalDouble surface = DeepWater.openSurfaceOver(level, placeInWater(p));
		// Within the highest block of the water, where a boat would float.
		double afloat = surface.orElse(p.getY()) - 0.01;
		return KrakenRules.mayTakeSwimmer(surface.isPresent(), isAboard(p),
				level.dimension() == Level.OVERWORLD,
				DeepWater.isOcean(level, BlockPos.containing(p.getX(), afloat, p.getZ())),
				DeepWater.depthBelow(level, p.getX(), afloat, p.getZ(), c.kraken().minDepth()),
				false, encounterNear, creativeOrSpectator, peaceful, c);
	}

	/** Whether they are in a boat, which it comes for in its own way, or are carried off by a night-gaunt. */
	static boolean isAboard(ServerPlayer p) {
		return p.getVehicle() instanceof AbstractBoat || GauntDirector.isCarried(p);
	}

	/** Whether the player is in water, or rides something that is. To be asked only of one who is not aboard a boat. */
	static boolean isInWater(ServerPlayer p) {
		return p.isInWater() || p.isPassenger() && p.getVehicle().isInWater();
	}

	/** Where the player's feet are or, if they only ride in the water with their feet above it, where its feet are. */
	static Vec3 placeInWater(ServerPlayer p) {
		return p.isPassenger() && !p.isInWater() ? p.getVehicle().position() : p.position();
	}

	static boolean isSwimmingOnItsWaters(ServerPlayer p, HorrorConfig c) {
		return p.isAlive() && mayTake(p, false, false, false, c);
	}

	/** Whether the boat floats where the kraken comes, whoever may be in it. */
	static boolean isOnItsWaters(AbstractBoat boat, HorrorConfig c) {
		ServerLevel level = (ServerLevel) boat.level();
		return KrakenRules.mayCome(true, level.dimension() == Level.OVERWORLD,
				DeepWater.isOcean(level, boat.blockPosition()),
				DeepWater.depthBelow(level, boat.getX(), boat.getY(), boat.getZ(), c.kraken().minDepth()),
				false, false, false, level.getDifficulty() == Difficulty.PEACEFUL, c);
	}

	/** Whether the player is where the kraken comes, in a boat or swimming at any depth, whatever else may keep it away. */
	public static boolean isOnItsWaters(ServerPlayer p) {
		HorrorConfig c = EldritchHorror.config();
		return p.isAlive() && mayCome(p, false, false, false, false, c) || isSwimmingOnItsWaters(p, c);
	}

	/* The encounters */

	/**
	 * Has the kraken come at once for the boat that this player is in, whoever they are, or for them if they swim,
	 * however lately it came or was killed. False if they are not on deep ocean, if a warding float guards them, if there
	 * is an encounter near already, or in Peaceful. A swimmer in creative mode is left alone too, as it could not hold them.
	 */
	public static boolean rise(ServerPlayer p) {
		return rise(p, EldritchHorror.config());
	}

	/** As {@link #rise(ServerPlayer)}, under other settings than those read at startup. */
	public static boolean rise(ServerPlayer p, HorrorConfig c) {
		if (WardingFloats.isGuarded(p, c)) {
			return false;
		}
		if (p.isAlive() && mayCome(p, false, false, c)) {
			begin(p, c);
			return true;
		}
		if (mayTake(p, false, c)) {
			beginForSwimmer(p, c);
			return true;
		}
		return false;
	}

	private static void begin(ServerPlayer p, HorrorConfig c) {
		add(new KrakenAttack(p.level(), (AbstractBoat) p.getVehicle(), c));
	}

	private static void beginForSwimmer(ServerPlayer p, HorrorConfig c) {
		add(new SwimmerAttack(p, c));
	}

	static void add(KrakenVisit visit) {
		visit.level().getAttachedOrCreate(VISITS, ArrayList::new).add(visit);
	}

	/** Ends the encounter that this player is in or, failing that, the nearest. False if there is none near them. */
	public static boolean end(ServerPlayer p) {
		Optional<KrakenVisit> visit = near(p);
		visit.ifPresent(KrakenDirector::end);
		return visit.isPresent();
	}

	private static Optional<KrakenVisit> near(ServerPlayer p) {
		return visits(p.level()).stream()
				.filter(going -> going.isFor(p)).findFirst()
				.or(() -> nearest(p.level(), p.position(), EldritchHorror.config()));
	}

	/** What health a kraken has left, and how much it came with. */
	public record Health(int left, int full) {
	}

	/** The health of the kraken of the encounter that this player is in or, failing that, of the nearest. */
	public static Optional<Health> health(ServerPlayer p) {
		return near(p).map(visit -> visit.shade().life().health());
	}

	public static void end(KrakenVisit visit) {
		visit.end();
		forgetThoseOver(visit.level());
	}

	/**
	 * Whether this player may ride this now. One whom a tentacle holds in the water may not, or any boat would free them.
	 * Only a night-gaunt takes them from it.
	 */
	public static boolean mayGetOnto(ServerPlayer p, Entity vehicle) {
		return vehicle instanceof NightGauntEntity || visits(p.level()).stream().noneMatch(visit -> visit.holds(p));
	}

	/** To be called as an operator teleports something, before it moves. Such a boat, rider or swimmer is let go. */
	public static void onTeleport(Entity entity) {
		if (entity.level() instanceof ServerLevel level) {
			visits(level).forEach(visit -> visit.onTeleport(entity));
		}
	}

	/** To be called as the server moves a player in any way, before it does. Such a swimmer is let go. */
	public static void onMoved(ServerPlayer p) {
		if (p != gettingOff) {
			visits(p.level()).forEach(visit -> visit.onMoved(p));
		}
	}

	/** To be called with what puts them beside what they rode. It moves them as chorus fruit does, but by their own feet. */
	public static void gettingOff(ServerPlayer p, Runnable putBeside) {
		gettingOff = p;
		try {
			putBeside.run();
		} finally {
			gettingOff = null;
		}
	}

	/** Those going on in this dimension. */
	public static List<KrakenVisit> visits(ServerLevel level) {
		return List.copyOf(level.getAttachedOrElse(VISITS, List.of()));
	}

	/** Those of them that are for a boat. */
	public static List<KrakenAttack> attacks(ServerLevel level) {
		return visits(level).stream().filter(KrakenAttack.class::isInstance).map(KrakenAttack.class::cast).toList();
	}

	/** Lets one tick pass for the encounters in this dimension. */
	public static void tickAttacks(ServerLevel level) {
		for (KrakenVisit visit : visits(level)) {
			if (visit.shade().life().isDead()) {
				KrakenDeath.of(visit);
			} else {
				visit.tick();
			}
		}
		forgetThoseOver(level);
	}

	private static void forgetThoseOver(ServerLevel level) {
		level.getAttachedOrElse(VISITS, new ArrayList<>()).removeIf(KrakenVisit::isOver);
	}

	/** The nearest encounter, if it is so near that no other may begin here. */
	private static Optional<KrakenVisit> nearest(ServerLevel level, Vec3 place, HorrorConfig c) {
		return visits(level).stream()
				.filter(visit -> distance(visit, place) < c.kraken().separation())
				.min(Comparator.comparingDouble(visit -> distance(visit, place)));
	}

	private static double distance(KrakenVisit visit, Vec3 place) {
		return visit.place().subtract(place).horizontalDistance();
	}
}
