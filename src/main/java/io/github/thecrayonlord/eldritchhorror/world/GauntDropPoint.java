package io.github.thecrayonlord.eldritchhorror.world;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Judges whether a night-gaunt may set a player down at a spot, by what a fall from above would meet there.
 * Land that is not loaded is never loaded to look, and is never safe.
 */
public final class GauntDropPoint {
	private GauntDropPoint() {
	}

	/** Whether a player falling here would come down somewhere that does them no harm beyond the fall itself. */
	public static boolean isSafeBelow(ServerLevel level, double x, double z) {
		return isSafeBelow(level, x, z, level.getMinY());
	}

	/** As {@link #isSafeBelow(ServerLevel, double, double)}, looking no lower than this height. */
	public static boolean isSafeBelow(ServerLevel level, double x, double z, int lowest) {
		// What touches the landing place may be in the chunk next to it.
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (!isLoaded(level, x + dx, z + dz)) {
					return false;
				}
			}
		}
		return firstMet(level, x, z, lowest).map(met -> isGoodLanding(level, met)).orElse(false);
	}

	/**
	 * The height of the top of what a fall here would meet: ground, a roof, or the surface of a liquid.
	 * The bottom of the world if there is nothing, or if the land is not loaded.
	 */
	public static double groundHeight(ServerLevel level, double x, double z) {
		if (!isLoaded(level, x, z)) {
			return level.getMinY();
		}
		return firstMet(level, x, z, level.getMinY())
				.map(met -> {
					BlockState state = level.getBlockState(met);
					double top = hasNothingToStandOn(level, met, state)
							? state.getFluidState().getHeight(level, met)
							: state.getCollisionShape(level, met).max(Direction.Axis.Y);
					return met.getY() + top;
				})
				.orElse((double) level.getMinY());
	}

	private static boolean isLoaded(ServerLevel level, double x, double z) {
		return level.isLoaded(BlockPos.containing(x, level.getMinY(), z));
	}

	/** The highest block in this column that a fall does not pass through, from the top of the land down. */
	private static Optional<BlockPos> firstMet(ServerLevel level, double x, double z, int lowest) {
		BlockPos column = BlockPos.containing(x, 0, z);
		int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, column.getX(), column.getZ()) - 1;
		for (int y = top; y >= lowest; y--) {
			BlockPos pos = column.atY(y);
			BlockState state = level.getBlockState(pos);
			if (!state.getFluidState().isEmpty() || !state.getCollisionShape(level, pos).isEmpty()) {
				return Optional.of(pos);
			}
		}
		return Optional.empty();
	}

	/** A sturdy floor or deep enough water, with room above it and nothing harmful about. */
	private static boolean isGoodLanding(ServerLevel level, BlockPos met) {
		BlockPos floor = met;
		BlockState state = level.getBlockState(met);
		if (hasNothingToStandOn(level, met, state)) {
			if (!state.getFluidState().is(FluidTags.WATER)) {
				return false;
			}
			BlockPos under = met.below();
			BlockState below = level.getBlockState(under);
			boolean deep = below.getFluidState().is(FluidTags.WATER) && hasNothingToStandOn(level, under, below);
			if (!deep) {
				if (!below.isFaceSturdy(level, under, Direction.UP)) {
					return false;
				}
				floor = under;
			}
		} else if (!state.isFaceSturdy(level, met, Direction.UP)) {
			return false;
		}
		return isOpen(level, met.above()) && isOpen(level, met.above(2)) && !isHarmAbout(level, floor, met);
	}

	private static boolean hasNothingToStandOn(ServerLevel level, BlockPos pos, BlockState state) {
		return state.getCollisionShape(level, pos).isEmpty();
	}

	/** Air, or what gives way to a player as air does, such as short grass or a dusting of snow. */
	private static boolean isOpen(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty()
				&& hasNothingToStandOn(level, pos, state);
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
