package io.github.thecrayonlord.eldritchhorror.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Finds the warding lanterns that players have placed. */
public final class WardingLanterns {
	private WardingLanterns() {
	}

	/** Whether a placed warding lantern is within this many blocks. There is no such block yet, so never. */
	public static boolean isNear(ServerLevel level, BlockPos pos, int radius) {
		return false;
	}
}
