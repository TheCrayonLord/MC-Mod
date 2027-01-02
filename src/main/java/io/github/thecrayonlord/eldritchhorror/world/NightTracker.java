package io.github.thecrayonlord.eldritchhorror.world;

import com.mojang.serialization.Codec;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.NightTally;
import io.github.thecrayonlord.eldritchhorror.core.StageRules;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.clock.ClockTimeMarkers;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Counts each player's nights and moves them through the stages. Night is read from the
 * Overworld's clock, whichever dimension the player is in.
 *
 * <p>Each player carries the night they are in the middle of, so a night starts and ends once
 * for them however the time changes, and through death, dimension change and logging out. A
 * player who was away at dusk has it when they arrive. What dusk brings waits for a player who is not
 * on the surface until they are, but not past dawn.
 */
public final class NightTracker {
	/** The dark part of Minecraft's day, as times of day. */
	private static final long DAY_LENGTH = 24000;
	private static final long NIGHT_START = 12542;
	private static final long NIGHT_END = 23460;

	private static final int SAMPLE_INTERVAL = 20;

	/** The index of the night the player is in the middle of. Absent by day. */
	private static final AttachmentType<Long> CURRENT_NIGHT = AttachmentRegistry.create(
			EldritchHorror.id("current_night"), builder -> builder.persistent(Codec.LONG).copyOnDeath());

	/** Present while the dusk of the player's current night has yet to move them through the stages. */
	private static final AttachmentType<Boolean> DUSK_TO_COME = AttachmentRegistry.create(
			EldritchHorror.id("dusk_to_come"), builder -> builder.persistent(Codec.BOOL).copyOnDeath());

	private NightTracker() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(NightTracker::tickAll);
		EntitySleepEvents.STOP_SLEEPING.register((entity, bed) -> {
			if (entity instanceof ServerPlayer player && player.isSleepingLongEnough()) {
				sleptThrough(player);
				if (sleepJustEnded(player.level())) {
					ScreecherDirector.nightSkipped(player.level().getServer());
				}
			}
		});
	}

	public static boolean isNight(ServerLevel level) {
		long timeOfDay = Math.floorMod(level.getOverworldClockTime(), DAY_LENGTH);
		return timeOfDay >= NIGHT_START && timeOfDay < NIGHT_END;
	}

	/** Whether the night began no more than this many ticks ago. */
	static boolean isDusk(ServerLevel level, int duskTicks) {
		long timeOfDay = Math.floorMod(level.getOverworldClockTime(), DAY_LENGTH);
		return timeOfDay >= NIGHT_START && timeOfDay < NIGHT_START + duskTicks;
	}

	/** The day number of the current or most recent dusk; -1 before the world's first. */
	public static long nightIndex(ServerLevel level) {
		return Math.floorDiv(level.getOverworldClockTime() - NIGHT_START, DAY_LENGTH);
	}

	private static void tickAll(MinecraftServer server) {
		boolean sampling = server.getTickCount() % SAMPLE_INTERVAL == 0;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			tick(player);
			if (sampling) {
				sample(player);
			}
		}
	}

	/** Ends the player's night if it is over, and starts one if it has begun. */
	public static void tick(ServerPlayer p) {
		boolean night = isNight(p.level());
		long index = nightIndex(p.level());

		Long current = p.getAttached(CURRENT_NIGHT);
		if (current != null && !(night && current == index)) {
			if (p.isSleepingLongEnough()) {
				// Day came by itself while they were still in bed.
				sleptThrough(p);
			}
			endNight(p, current);
			current = null;
		}
		// A night already counted can only be seen again if the time was set back.
		if (current == null && night && index != PlayerHorror.get(p).lastCountedNight()) {
			startNight(p, index);
		}
	}

	/**
	 * Records where the player is spending the night they are in the middle of, if any. The first time
	 * that is on the surface, dusk does its work.
	 */
	public static void sample(ServerPlayer p) {
		if (!p.hasAttached(CURRENT_NIGHT)) {
			return;
		}
		PlayerHorror state = PlayerHorror.get(p);
		if (p.level().dimension() != Level.OVERWORLD) {
			state = state.withTicksAdded(0, 0, SAMPLE_INTERVAL);
		} else if (isOnSurface(p)) {
			if (p.hasAttached(DUSK_TO_COME)) {
				p.removeAttached(DUSK_TO_COME);
				applyDusk(p);
				state = PlayerHorror.get(p);
			}
			state = state.withTicksAdded(SAMPLE_INTERVAL, 0, 0);
		} else {
			state = state.withTicksAdded(0, SAMPLE_INTERVAL, 0);
		}
		PlayerHorror.set(p, state);
	}

	/**
	 * Called when a player gets up after a full sleep, before the night they slept through has
	 * been counted. Does nothing if it is still night, or if they slept through no night.
	 */
	public static void sleptThrough(ServerPlayer p) {
		ServerLevel level = p.level();
		if (isNight(level)) {
			return;
		}
		if (!p.hasAttached(CURRENT_NIGHT)) {
			// In rain or thunder a player can sleep before dusk, and so never see the night begin.
			long skipped = nightIndex(level);
			if (!sleepJustEnded(level) || skipped == PlayerHorror.get(p).lastCountedNight()) {
				return;
			}
			// Dusk passed them by, so the omen or the new stage it would have brought waits for the next.
			p.setAttached(CURRENT_NIGHT, skipped);
		}
		HorrorConfig config = EldritchHorror.config();
		PlayerHorror state = PlayerHorror.get(p);
		if (!state.sleptThisNight()) {
			PlayerHorror.set(p, state.withSleep(
					Math.min(config.sanity().sanityMax(), state.sanity() + config.sanity().restoreSleep())));
		}
	}

	/** Whether the clock stands exactly where skipping the night by sleep puts it. */
	private static boolean sleepJustEnded(ServerLevel level) {
		return level.clockManager().isAtTimeMarker(
				level.registryAccess().getOrThrow(WorldClocks.OVERWORLD), ClockTimeMarkers.WAKE_UP_FROM_SLEEP);
	}

	private static void startNight(ServerPlayer p, long index) {
		p.setAttached(CURRENT_NIGHT, index);
		p.setAttached(DUSK_TO_COME, true);
		// At once, so that a night cut short still counts for where it was spent.
		sample(p);
	}

	/** Gives up what the dusk of the player's current night has yet to bring them, if anything. */
	public static void forgoDusk(ServerPlayer p) {
		p.removeAttached(DUSK_TO_COME);
	}

	/** To be called for a player on the surface. */
	private static void applyDusk(ServerPlayer p) {
		HorrorConfig config = EldritchHorror.config();
		PlayerHorror state = PlayerHorror.get(p);
		int lastStage = config.lastStage();

		StageRules.Advance advance = StageRules.atDusk(state.stage(), state.omenPending(), state.nightCount(),
				true, config);
		if (advance.stage() >= lastStage) {
			advance = new StageRules.Advance(lastStage, false);
		}
		PlayerHorror.set(p, state.withAdvance(advance));
		if (advance.omenPending() && !state.omenPending()) {
			Omens.begin(p, advance.stage() + 1);
		}
	}

	private static void endNight(ServerPlayer p, long index) {
		PlayerHorror state = PlayerHorror.get(p);
		double weight = NightTally.weight(state.surfaceTicks(), state.undergroundTicks(), state.otherDimTicks(),
				state.sleptThisNight(), EldritchHorror.config());
		PlayerHorror.set(p, state.withNightCounted(index, weight));
		p.removeAttached(CURRENT_NIGHT);
		p.removeAttached(DUSK_TO_COME);
		DeepOneDirector.onNightEnded(p, index);
	}

	/** Anywhere in the Overworld that is not underground, indoors included. */
	private static boolean isOnSurface(ServerPlayer p) {
		return p.level().dimension() == Level.OVERWORLD && !isUnderground(p);
	}

	/** Whether the player is underground in the Overworld. Judged at the eyes. */
	static boolean isUnderground(ServerPlayer p) {
		ServerLevel level = p.level();
		BlockPos eyes = BlockPos.containing(p.getEyePosition());
		return level.dimension() == Level.OVERWORLD
				&& NightTally.isUnderground(hasOpenSky(level, eyes), eyes.getY(), level.getSeaLevel());
	}

	/**
	 * Whether the light of the sky reaches this spot in full, or would but for water. Kelp and other
	 * water plants are part of the water. Any other block that dims or shades the light is a roof.
	 */
	public static boolean hasOpenSky(ServerLevel level, BlockPos pos) {
		// Water dims the light of the sky, so look for it from the surface.
		BlockPos.MutableBlockPos up = pos.mutable();
		while (!level.canSeeSky(up)) {
			up.move(Direction.UP);
			if (level.isOutsideBuildHeight(up) || !isAirOrWater(level, up)) {
				return false;
			}
		}
		return true;
	}

	private static boolean isAirOrWater(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.isAir()
				|| state.getFluidState().is(FluidTags.WATER) && state.getCollisionShape(level, pos).isEmpty();
	}
}
