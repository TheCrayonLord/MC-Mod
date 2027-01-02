package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherAdaptation;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherSchedule;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import io.github.thecrayonlord.eldritchhorror.sound.ModSounds;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Decides when the screecher comes and for whom, gives the warning, and records how each visit
 * ended. There is at most one visit at a time in the world.
 *
 * <p>A visit on which it comes counts as dodged unless it ran its course: it was driven off, it
 * hunted until dawn, or its target died.
 *
 * <p>How far a visit has got is not saved, only that one is on and whether ending it now would be a
 * dodge: if the server stops during a visit, that visit is over.
 */
public final class ScreecherDirector {
	/** The stage from which a player hears the screecher, and the one from which it comes for them. */
	private static final int HEARD_FROM_STAGE = 2;
	private static final int COMES_FROM_STAGE = 3;

	private static final int TICKS_PER_SECOND = 20;
	/** How many directions are tried when an operator summons it. */
	private static final int SUMMON_DIRECTIONS = 4;

	/** What came of an attempt to start a visit. */
	public enum Start {
		STARTED,
		ALREADY_ACTIVE,
		/** The player is dead, a spectator or outside the Overworld. */
		BAD_TARGET,
		DAY,
		PEACEFUL,
		/** There is nowhere near the player for it to appear. */
		NO_ROOM
	}

	private static final class Visit {
		private final ServerPlayer target;
		private final long night;
		/** Whether the screecher comes at the end of the warning, and is not only heard. */
		private final boolean comes;
		/** The level direction, as seen by the target, in which it is heard and from which it arrives. */
		private final Vec3 direction;
		private long warningTicks;
		private int failedArrivals;
		/** Null during the warning. */
		private @Nullable ScreecherEntity screecher;
		/** Whether the rest of the night was skipped by sleep. */
		private boolean nightSkipped;
		/** Whether it is settled how this visit ends, though the screecher may still be on its way out. */
		private boolean settled;

		private Visit(ServerPlayer target, boolean comes, double angle) {
			this.target = target;
			this.night = NightTracker.nightIndex(target.level());
			this.comes = comes;
			this.direction = new Vec3(Math.cos(angle), 0, Math.sin(angle));
		}
	}

	private static @Nullable Visit visit;

	private ScreecherDirector() {
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTED.register(ScreecherDirector::recover);
		ServerTickEvents.END_SERVER_TICK.register(ScreecherDirector::tick);
		ScreecherEntity.VISIT_ENDED.register(ScreecherDirector::screecherGone);
		EntitySleepEvents.ALLOW_SLEEPING.register((player, bed) ->
				player instanceof ServerPlayer p && blocksSleep(p) ? Player.BedSleepingProblem.NOT_SAFE : null);
	}

	/** Ends the visit that was on when the server last stopped, if any. Called as the server starts. */
	public static void recover(MinecraftServer server) {
		visit = null;
		if (WorldHorror.get(server).visitActive()) {
			endVisit(server);
		}
	}

	/** Moves the visit that is on forward by one tick, then counts a new night if one has begun. */
	public static void tick(MinecraftServer server) {
		ServerLevel overworld = server.overworld();
		if (visit != null) {
			tickVisit(overworld, visit);
		}
		tickSchedule(overworld);
	}

	/* Starting a visit */

	private static void tickSchedule(ServerLevel overworld) {
		MinecraftServer server = overworld.getServer();
		WorldHorror world = WorldHorror.get(server);
		long night = NightTracker.nightIndex(overworld);
		if (!NightTracker.isNight(overworld) || night == world.lastTickedNight()
				|| server.getPlayerList().getPlayers().stream().noneMatch(ScreecherDirector::hearsIt)) {
			return;
		}
		world.setLastTickedNight(night);
		if (visit != null) {
			// The wait for the next one is drawn when this one ends.
			return;
		}
		int left = Math.max(0, world.nightsUntilVisit() - 1);
		world.setNightsUntilVisit(left);
		if (left == 0) {
			// With nobody to visit it stays due, and is tried again the next night.
			List<ServerPlayer> targets = overworld.players().stream()
					.filter(player -> hearsIt(player) && isGoodTarget(player)).toList();
			if (!targets.isEmpty()) {
				startVisit(server, targets.get(ThreadLocalRandom.current().nextInt(targets.size())));
			}
		}
	}

	private static boolean hearsIt(ServerPlayer player) {
		return PlayerHorror.get(player).stage() >= HEARD_FROM_STAGE;
	}

	/** Whether the player is alive and about in the Overworld. */
	static boolean isGoodTarget(ServerPlayer player) {
		return player.isAlive() && !player.isRemoved() && !player.isSpectator()
				&& player.level().dimension() == Level.OVERWORLD;
	}

	/** Starts the warning for this player. It only ends with the screecher if they are far enough on. */
	public static Start startVisit(MinecraftServer server, ServerPlayer target) {
		Start result = canStart(target);
		if (result == Start.STARTED) {
			boolean comes = PlayerHorror.get(target).stage() >= COMES_FROM_STAGE;
			begin(server, new Visit(target, comes, randomAngle()));
		}
		return result;
	}

	/** Brings the screecher to this player at once, whatever their stage. */
	public static Start summon(MinecraftServer server, ServerPlayer target) {
		Start result = canStart(target);
		if (result != Start.STARTED) {
			return result;
		}
		double angle = randomAngle();
		for (int i = 0; i < SUMMON_DIRECTIONS; i++) {
			Visit summoned = new Visit(target, true, angle + i * 2 * Math.PI / SUMMON_DIRECTIONS);
			if (arrive(server, summoned)) {
				begin(server, summoned);
				return Start.STARTED;
			}
		}
		return Start.NO_ROOM;
	}

	/** {@link Start#STARTED} if nothing stands in the way of a visit to this player. */
	private static Start canStart(ServerPlayer target) {
		if (visit != null) {
			return Start.ALREADY_ACTIVE;
		}
		if (!isGoodTarget(target)) {
			return Start.BAD_TARGET;
		}
		if (!NightTracker.isNight(target.level())) {
			return Start.DAY;
		}
		return target.level().getDifficulty() == Difficulty.PEACEFUL ? Start.PEACEFUL : Start.STARTED;
	}

	private static void begin(MinecraftServer server, Visit started) {
		visit = started;
		WorldHorror world = WorldHorror.get(server);
		world.setVisitActive(true);
		world.setVisitDodgeable(started.comes);
	}

	private static double randomAngle() {
		return ThreadLocalRandom.current().nextDouble(2 * Math.PI);
	}

	/* During a visit */

	private static void tickVisit(ServerLevel overworld, Visit v) {
		if (v.screecher != null) {
			// Left so far behind that it can no longer move, it would never get to leave by itself.
			if (!overworld.isPositionEntityTicking(v.screecher.blockPosition())) {
				v.screecher.discard();
			} else if (v.screecher.isLeaving()) {
				settle(overworld, v);
			}
		} else if (isGoodTarget(v.target) && NightTracker.isNight(overworld)
				&& NightTracker.nightIndex(overworld) == v.night) {
			tickWarning(overworld, v);
		} else {
			settle(overworld, v);
			endVisit(overworld.getServer());
		}
	}

	private static void tickWarning(ServerLevel overworld, Visit v) {
		HorrorConfig c = EldritchHorror.config();
		if (v.warningTicks == ticks(c.screecher().firstScreechSeconds())) {
			screech(overworld, v, ModSounds.SCREECH_FAR);
		}
		if (v.warningTicks == ticks(c.screecher().secondScreechSeconds())) {
			screech(overworld, v, v.comes ? ModSounds.SCREECH_NEAR : ModSounds.SCREECH_FAR);
			if (!v.comes) {
				endVisit(overworld.getServer());
				return;
			}
		}
		long overdue = v.warningTicks - ticks(c.screecher().arrivalSeconds());
		if (overdue >= 0 && overdue % ticks(c.screecher().spawnRetrySeconds()) == 0
				&& !arrive(overworld.getServer(), v)) {
			v.failedArrivals++;
			if (v.failedArrivals > c.screecher().spawnRetries()) {
				endVisit(overworld.getServer());
			}
		}
		v.warningTicks++;
	}

	private static long ticks(int seconds) {
		return (long) seconds * TICKS_PER_SECOND;
	}

	/** Plays a sound from where it will arrive, to everyone in the target's group. */
	private static void screech(ServerLevel overworld, Visit v, Holder<SoundEvent> sound) {
		HorrorConfig c = EldritchHorror.config();
		Vec3 source = v.target.getEyePosition().add(v.direction.scale(c.screecher().spawnDistance()));
		for (ServerPlayer player : overworld.players()) {
			if (player.closerThan(v.target, c.nights().groupRadius())) {
				ModSounds.playTo(player, sound, SoundSource.HOSTILE, source);
			}
		}
	}

	/** Brings the screecher into the world for this visit. False if there is no place for it. */
	private static boolean arrive(MinecraftServer server, Visit v) {
		ServerLevel level = v.target.level();
		ScreecherEntity screecher = ModEntities.SCREECHER.create(level, EntitySpawnReason.EVENT);
		if (screecher == null || !ScreecherSpawnPoint.moveTo(screecher, v.target, v.direction)) {
			return false;
		}
		screecher.beginVisit(v.target, WorldHorror.get(server).adaptations());
		if (!level.addFreshEntity(screecher)) {
			return false;
		}
		v.screecher = screecher;
		return true;
	}

	/** Whether the screecher is too near for this player to sleep. */
	public static boolean blocksSleep(ServerPlayer p) {
		return visit != null && visit.screecher != null && visit.screecher.level() == p.level()
				&& visit.screecher.closerThan(p, EldritchHorror.config().screecher().sleepBlockRadius());
	}

	/** Whether the screecher, or the one it is coming for, is near enough to this player to concern them. */
	static boolean isVisitNear(ServerPlayer p) {
		// They can be in different dimensions, if the target has just left the one it came to.
		return visit != null && (isInGroupOf(p, visit.target) || isInGroupOf(p, visit.screecher));
	}

	private static boolean isInGroupOf(ServerPlayer p, @Nullable Entity other) {
		return other != null && other.level() == p.level()
				&& p.closerThan(other, EldritchHorror.config().nights().groupRadius());
	}

	/* The end of a visit */

	/** Called when players have slept the night away. That dodges the screecher, even one that had arrived. */
	static void nightSkipped(MinecraftServer server) {
		if (visit == null) {
			return;
		}
		visit.nightSkipped = true;
		if (visit.screecher == null) {
			endVisit(server);
		}
	}

	/**
	 * To be called as soon as the visit is ending, so that nothing which happens while the screecher
	 * is on its way out changes whether it was dodged.
	 */
	private static void settle(ServerLevel overworld, Visit v) {
		if (v.settled) {
			return;
		}
		v.settled = true;
		if (ranItsCourse(overworld, v)) {
			WorldHorror.get(overworld.getServer()).setVisitDodgeable(false);
		}
	}

	private static boolean ranItsCourse(ServerLevel overworld, Visit v) {
		if (v.target.isDeadOrDying()) {
			return true;
		}
		if (v.screecher == null) {
			return false;
		}
		boolean dawn = !NightTracker.isNight(overworld) || NightTracker.nightIndex(overworld) != v.night;
		return v.screecher.isDrivenOff() || dawn && !v.nightSkipped;
	}

	private static void screecherGone(ScreecherEntity screecher) {
		if (visit == null || visit.screecher != screecher) {
			return;
		}
		MinecraftServer server = visit.target.level().getServer();
		settle(server.overworld(), visit);
		if (screecher.isDrivenOff()) {
			WorldHorror world = WorldHorror.get(server);
			world.setAdaptations(ScreecherAdaptation.afterDriveOff(world.adaptations(), screecher.damageThisVisit(),
					EldritchHorror.config()));
		}
		endVisit(server);
	}

	/** Ends the visit that is on at once, as neither dodged nor driven off. False if there is none. */
	public static boolean dismiss(MinecraftServer server) {
		if (visit == null) {
			return false;
		}
		ScreecherEntity screecher = visit.screecher;
		WorldHorror.get(server).setVisitDodgeable(false);
		endVisit(server);
		if (screecher != null) {
			screecher.discard();
		}
		return true;
	}

	private static void endVisit(MinecraftServer server) {
		visit = null;
		WorldHorror world = WorldHorror.get(server);
		boolean dodged = world.visitDodgeable();
		world.setVisitActive(false);
		world.setVisitDodgeable(false);
		world.setLastVisitDodged(dodged);
		world.setNightsUntilVisit(ScreecherSchedule.nextInterval(ThreadLocalRandom.current(), dodged,
				EldritchHorror.config()));
	}
}
