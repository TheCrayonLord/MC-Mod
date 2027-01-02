package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** The stage of a place, which is set by the least advanced player near it. */
public final class GroupStage {
	private GroupStage() {
	}

	/** The lowest stage among this level's players within the group radius, or the largest int if there are none. */
	public static int effectiveStage(ServerLevel level, Vec3 pos, HorrorConfig c) {
		double radius = c.nights().groupRadius();
		return level.players().stream()
				.filter(player -> player.distanceToSqr(pos) <= radius * radius)
				.mapToInt(player -> PlayerHorror.get(player).stage())
				.min()
				.orElse(Integer.MAX_VALUE);
	}
}
