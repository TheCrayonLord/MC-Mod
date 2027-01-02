package io.github.thecrayonlord.eldritchhorror.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.StageRules;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.level.ServerPlayer;

/**
 * Everything the mod remembers about one player. Saved with the player, and kept through
 * death and the return from the End.
 */
public record PlayerHorror(
		double nightCount,
		int stage,
		boolean omenPending,
		double sanity,
		long lastCountedNight,
		long surfaceTicks,
		long undergroundTicks,
		long otherDimTicks,
		boolean sleptThisNight) {

	/** The night index before a world's first dusk, so never the index of a real night. */
	private static final long NO_NIGHT = -1;

	public static final Codec<PlayerHorror> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.DOUBLE.fieldOf("night_count").forGetter(PlayerHorror::nightCount),
			Codec.INT.fieldOf("stage").forGetter(PlayerHorror::stage),
			Codec.BOOL.fieldOf("omen_pending").forGetter(PlayerHorror::omenPending),
			Codec.DOUBLE.fieldOf("sanity").forGetter(PlayerHorror::sanity),
			Codec.LONG.fieldOf("last_counted_night").forGetter(PlayerHorror::lastCountedNight),
			Codec.LONG.fieldOf("surface_ticks").forGetter(PlayerHorror::surfaceTicks),
			Codec.LONG.fieldOf("underground_ticks").forGetter(PlayerHorror::undergroundTicks),
			Codec.LONG.fieldOf("other_dim_ticks").forGetter(PlayerHorror::otherDimTicks),
			Codec.BOOL.fieldOf("slept_this_night").forGetter(PlayerHorror::sleptThisNight)
	).apply(instance, PlayerHorror::new));

	private static final AttachmentType<PlayerHorror> ATTACHMENT = AttachmentRegistry.create(
			EldritchHorror.id("player"), builder -> builder.persistent(CODEC).copyOnDeath());

	/** Makes the saved state known to the game. Must run before any player is loaded. */
	public static void register() {
		// Loading this class registers the attachment.
	}

	public static PlayerHorror fresh(HorrorConfig c) {
		return new PlayerHorror(0, 1, false, c.sanity().sanityMax(), NO_NIGHT, 0, 0, 0, false);
	}

	public static PlayerHorror get(ServerPlayer p) {
		return p.getAttachedOrGet(ATTACHMENT, () -> fresh(EldritchHorror.config()));
	}

	public static void set(ServerPlayer p, PlayerHorror v) {
		p.setAttached(ATTACHMENT, v);
	}

	public PlayerHorror withAdvance(StageRules.Advance advance) {
		return new PlayerHorror(nightCount, advance.stage(), advance.omenPending(), sanity, lastCountedNight,
				surfaceTicks, undergroundTicks, otherDimTicks, sleptThisNight);
	}

	public PlayerHorror withNightCount(double newCount) {
		return new PlayerHorror(newCount, stage, omenPending, sanity, lastCountedNight,
				surfaceTicks, undergroundTicks, otherDimTicks, sleptThisNight);
	}

	PlayerHorror withTicksAdded(long surface, long underground, long otherDim) {
		return new PlayerHorror(nightCount, stage, omenPending, sanity, lastCountedNight,
				surfaceTicks + surface, undergroundTicks + underground, otherDimTicks + otherDim, sleptThisNight);
	}

	public PlayerHorror withSanity(double newSanity) {
		return new PlayerHorror(nightCount, stage, omenPending, newSanity, lastCountedNight,
				surfaceTicks, undergroundTicks, otherDimTicks, sleptThisNight);
	}

	PlayerHorror withSleep(double newSanity) {
		return new PlayerHorror(nightCount, stage, omenPending, newSanity, lastCountedNight,
				surfaceTicks, undergroundTicks, otherDimTicks, true);
	}

	/** The state once a night is over: its weight is counted and its own record is wiped. */
	PlayerHorror withNightCounted(long night, double weight) {
		return new PlayerHorror(nightCount + weight, stage, omenPending, sanity, night, 0, 0, 0, false);
	}
}
