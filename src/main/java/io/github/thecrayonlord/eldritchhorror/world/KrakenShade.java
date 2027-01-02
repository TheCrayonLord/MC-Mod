package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.Phase;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenShadowEntity;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Moves the shadow of one encounter: under its prey from one side to the other as a warning, and then back below it. It
 * is there by the time the tentacles rise, as they come out of it.
 */
final class KrakenShade {
	private static final int TICKS_PER_SECOND = 20;
	/** How far off the shadow comes from, and how far past its prey it goes, in blocks. */
	private static final double FROM = 12;
	private static final double BEYOND = 8;
	/** How much of the warning it takes to pass. The rest is for it to come about. */
	private static final double PASSING = 0.5;

	private final ServerLevel level;
	private final HorrorConfig c;
	private final float yaw;
	/** The way the prey points at first, along which the shadow passes. */
	private final Vec3 heading;
	private @Nullable KrakenShadowEntity shadow;

	KrakenShade(ServerLevel level, float yaw, HorrorConfig c) {
		this.level = level;
		this.c = c;
		this.yaw = yaw;
		this.heading = Vec3.directionFromRotation(0, yaw);
	}

	/** To be called every tick with where the prey is. It comes, and is heard, in the first phase only. */
	void passUnder(Vec3 prey, Phase phase, int ticksInPhase) {
		int depth = DeepWater.depthBelow(level, prey.x, prey.y, prey.z, c.krakenShadowDepth());
		double passed = ticksInPhase / (PASSING * c.krakenStirSeconds() * TICKS_PER_SECOND);
		double along = phase == Phase.STIRRING && passed <= 1 ? -FROM + (FROM + BEYOND) * passed : 0;
		Vec3 place = prey.add(heading.scale(along)).add(0, -depth, 0);
		if (shadow == null && phase == Phase.STIRRING && level.isPositionEntityTicking(BlockPos.containing(place))) {
			shadow = ModEntities.KRAKEN_SHADOW.create(level, EntitySpawnReason.EVENT);
			if (shadow != null) {
				shadow.snapTo(place, yaw, 0);
				level.addFreshEntity(shadow);
				KrakenAttack.playRumble(level, place);
			}
		}
		if (shadow != null) {
			shadow.glideTo(place);
		}
	}

	void sink() {
		if (shadow != null) {
			shadow.sink();
		}
	}
}
