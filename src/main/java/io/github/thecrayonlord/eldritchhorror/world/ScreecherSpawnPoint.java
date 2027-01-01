package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Finds the screecher a place to appear. */
public final class ScreecherSpawnPoint {
	private ScreecherSpawnPoint() {
	}

	/**
	 * Moves the screecher to solid ground with room for it, as near as there is to the spawn distance
	 * from its target in this level direction. A place that the target cannot see comes before
	 * any that they can. False, with the screecher left anywhere, if there is no place at all.
	 */
	public static boolean moveTo(ScreecherEntity screecher, ServerPlayer target, Vec3 direction) {
		HorrorConfig c = EldritchHorror.config();
		ServerLevel level = target.level();
		BlockPos ideal = BlockPos.containing(target.position().add(direction.scale(c.screecherSpawnDistance())));
		double farthest = c.screecherSpawnDistance() + c.screecherSpawnSearchRadius();

		Vec3 inView = null;
		for (BlockPos column : columnsAround(ideal, c.screecherSpawnSearchRadius())) {
			if (!level.isPositionEntityTicking(column)) {
				continue;
			}
			for (int y : floorsToTry(target, column, farthest)) {
				Vec3 feet = Vec3.atBottomCenterOf(column.atY(y));
				if (feet.distanceTo(target.position()) > farthest || !fits(screecher, feet)) {
					continue;
				}
				if (!isInView(screecher, target)) {
					place(screecher, feet, target);
					return true;
				}
				if (inView == null) {
					inView = feet;
				}
			}
		}
		if (inView == null) {
			return false;
		}
		place(screecher, inView, target);
		return true;
	}

	private static void place(ScreecherEntity screecher, Vec3 feet, ServerPlayer target) {
		screecher.snapTo(feet);
		screecher.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
	}

	/** One position for each column of blocks this near, the nearest first. */
	private static List<BlockPos> columnsAround(BlockPos center, int radius) {
		return BlockPos.betweenClosedStream(center.offset(-radius, 0, -radius), center.offset(radius, 0, radius))
				.map(BlockPos::immutable)
				.filter(pos -> pos.distSqr(center) <= (double) radius * radius)
				.sorted(Comparator.comparingDouble(pos -> pos.distSqr(center)))
				.toList();
	}

	/**
	 * The heights in this column at which there may be a floor. For a target underground that is any
	 * in reach, from their own height outwards; for any other, only the top of the land.
	 */
	private static int[] floorsToTry(ServerPlayer target, BlockPos column, double farthest) {
		ServerLevel level = target.level();
		if (!NightTracker.isUnderground(target)) {
			return new int[] {level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ())};
		}
		int ownHeight = target.getBlockY();
		return IntStream.rangeClosed(0, (int) farthest)
				.flatMap(off -> off == 0 ? IntStream.of(ownHeight) : IntStream.of(ownHeight + off, ownHeight - off))
				.filter(y -> !level.isOutsideBuildHeight(y))
				.toArray();
	}

	/** Moves the screecher there, and says whether it can stand in that place. */
	private static boolean fits(ScreecherEntity screecher, Vec3 feet) {
		ServerLevel level = (ServerLevel) screecher.level();
		BlockPos spot = BlockPos.containing(feet);
		BlockPos floor = spot.below();
		// The quick checks first, as in solid rock there are a great many places to rule out.
		if (!level.getBlockState(spot).getCollisionShape(level, spot).isEmpty()
				|| !level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) {
			return false;
		}
		screecher.snapTo(feet);
		return level.noCollision(screecher) && !level.containsAnyLiquid(screecher.getBoundingBox());
	}

	/** Whether the target is turned towards it, by however little, with nothing in between. */
	private static boolean isInView(ScreecherEntity screecher, ServerPlayer target) {
		Vec3 toScreecher = screecher.getEyePosition().subtract(target.getEyePosition());
		return target.getViewVector(1).dot(toScreecher) > 0 && screecher.isInSightOf(target);
	}
}
