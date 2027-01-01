package io.github.thecrayonlord.eldritchhorror.world;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * Judges whether a night-gaunt may set a player down at a spot, by what a fall from above would meet there.
 * Land that is not loaded is never loaded to look, and is never safe.
 */
public final class GauntDropPoint {
	private GauntDropPoint() {
	}

	/** Whether a player falling from here would come down somewhere that does them no harm beyond the fall itself. */
	public static boolean isSafeBelow(ServerLevel level, double x, double y, double z) {
		return isSafeBelow(level, x, y, z, level.getMinY());
	}

	/** As {@link #isSafeBelow(ServerLevel, double, double, double)}, looking no lower than this height. */
	public static boolean isSafeBelow(ServerLevel level, double x, double y, double z, int lowest) {
		// What touches the landing place may be in the chunk next to it.
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (!isLoaded(level, x + dx, z + dz)) {
					return false;
				}
			}
		}
		return firstMet(level, x, y, z, lowest).map(met -> isGoodLanding(level, met, x, z)).orElse(false);
	}

	/**
	 * The height of the top of what a fall from here would meet: ground, a roof, or the surface of a liquid.
	 * The bottom of the world if there is nothing, or if the land is not loaded.
	 */
	public static double groundHeight(ServerLevel level, double x, double y, double z) {
		if (!isLoaded(level, x, z)) {
			return level.getMinY();
		}
		return firstMet(level, x, y, z, level.getMinY())
				.map(met -> {
					BlockState state = level.getBlockState(met);
					double top = isUnderfoot(level, met, state, x, z)
							? state.getCollisionShape(level, met).max(Direction.Axis.Y)
							: state.getFluidState().getHeight(level, met);
					return met.getY() + top;
				})
				.orElse((double) level.getMinY());
	}

	private static boolean isLoaded(ServerLevel level, double x, double z) {
		return level.isLoaded(BlockPos.containing(x, level.getMinY(), z));
	}

	/** The highest block in this column, no higher than this, that a fall does not pass through. */
	private static Optional<BlockPos> firstMet(ServerLevel level, double x, double y, double z, int lowest) {
		BlockPos from = BlockPos.containing(x, y, z);
		// Above the top of the land there is nothing to look at.
		int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, from.getX(), from.getZ()) - 1;
		for (int height = Math.min(from.getY(), top); height >= lowest; height--) {
			BlockPos pos = from.atY(height);
			BlockState state = level.getBlockState(pos);
			if (!state.getFluidState().isEmpty() || isUnderfoot(level, pos, state, x, z)) {
				return Optional.of(pos);
			}
		}
		return Optional.empty();
	}

	/**
	 * Whether any of this block is in the way of a player falling at this spot. A ladder or an open trapdoor at
	 * the side of its block is not, and neither is what has no shape at all.
	 */
	private static boolean isUnderfoot(ServerLevel level, BlockPos pos, BlockState state, double x, double z) {
		double half = EntityTypes.PLAYER.getDimensions().width() / 2;
		double dx = x - pos.getX();
		double dz = z - pos.getZ();
		AABB feet = new AABB(dx - half, 0, dz - half, dx + half, 2, dz + half);
		return state.getCollisionShape(level, pos).toAabbs().stream().anyMatch(feet::intersects);
	}

	/** Something to land on or deep enough water, with room above it and nothing harmful about. */
	private static boolean isGoodLanding(ServerLevel level, BlockPos met, double x, double z) {
		BlockPos floor = met;
		BlockState state = level.getBlockState(met);
		if (!isUnderfoot(level, met, state, x, z)) {
			if (!state.getFluidState().is(FluidTags.WATER)) {
				return false;
			}
			BlockPos under = met.below();
			BlockState below = level.getBlockState(under);
			boolean solid = isUnderfoot(level, under, below, x, z);
			if (solid) {
				// Shallow water: the fall ends on what is under it.
				floor = under;
			} else if (!below.getFluidState().is(FluidTags.WATER)) {
				return false;
			}
		}
		return isOpen(level, met.above()) && isOpen(level, met.above(2)) && !isHarmAbout(level, floor, met);
	}

	/** Air, or what gives way to a player as air does, such as short grass or a dusting of snow. */
	private static boolean isOpen(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty()
				&& state.getCollisionShape(level, pos).isEmpty();
	}

	/**
	 * Whether anything harmful is in or next to the landing, corners included: from the floor up to just over
	 * the two blocks above what is met.
	 */
	private static boolean isHarmAbout(ServerLevel level, BlockPos floor, BlockPos met) {
		return BlockPos.betweenClosedStream(floor.offset(-1, 0, -1), met.offset(1, 3, 1))
				.anyMatch(pos -> isHarmful(level.getBlockState(pos)));
	}

	private static boolean isHarmful(BlockState state) {
		return state.getFluidState().is(FluidTags.LAVA)
				|| state.is(BlockTags.FIRE)
				|| state.is(BlockTags.CAMPFIRES)
				|| state.is(Blocks.LAVA_CAULDRON)
				|| state.is(Blocks.MAGMA_BLOCK)
				|| state.is(Blocks.CACTUS)
				|| state.is(Blocks.SWEET_BERRY_BUSH)
				|| state.is(Blocks.POWDER_SNOW);
	}
}
