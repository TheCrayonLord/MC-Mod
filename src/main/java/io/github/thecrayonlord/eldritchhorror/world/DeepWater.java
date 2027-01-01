package io.github.thecrayonlord.eldritchhorror.world;

import java.util.OptionalDouble;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.Nullable;

/**
 * Tells the open ocean from other water. Land that is not loaded is never loaded to look, and is neither ocean
 * nor water.
 */
public final class DeepWater {
	private DeepWater() {
	}

	/** Whether the biome here is one of the oceans. */
	public static boolean isOcean(ServerLevel level, BlockPos pos) {
		return loadedChunk(level, pos) != null && level.getBiome(pos).is(BiomeTags.IS_OCEAN);
	}

	/**
	 * How many blocks of water there are straight down, starting with the block below the one that this height is
	 * in, and counting no more than the limit. So the water that a floating boat sits in does not count.
	 *
	 * <p>A block counts if water fills it and nothing solid stands in it, as with kelp. Ice does not, and neither
	 * does a waterlogged slab or fence.
	 */
	public static int depthBelow(ServerLevel level, double x, double y, double z, int limit) {
		BlockPos.MutableBlockPos pos = BlockPos.containing(x, y, z).mutable();
		LevelChunk chunk = loadedChunk(level, pos);
		if (chunk == null) {
			return 0;
		}
		int depth = 0;
		while (depth < limit && isFullOfWater(chunk, pos.move(0, -1, 0))) {
			depth++;
		}
		return depth;
	}

	/**
	 * How high the surface of the water is here, within a block of this height. Empty if there is none, or if
	 * something solid lies on it.
	 */
	public static OptionalDouble surfaceNear(ServerLevel level, double x, double y, double z) {
		BlockPos.MutableBlockPos pos = BlockPos.containing(x, y + 1, z).mutable();
		LevelChunk chunk = loadedChunk(level, pos);
		if (chunk == null) {
			return OptionalDouble.empty();
		}
		for (int i = 0; i < 3; i++, pos.move(0, -1, 0)) {
			BlockState state = chunk.getBlockState(pos);
			if (state.getFluidState().is(FluidTags.WATER) && state.getCollisionShape(chunk, pos).isEmpty()) {
				BlockState above = chunk.getBlockState(pos.above());
				return above.getFluidState().isEmpty() && above.getCollisionShape(chunk, pos.above()).isEmpty()
						? OptionalDouble.of(pos.getY() + state.getFluidState().getHeight(chunk, pos))
						: OptionalDouble.empty();
			}
		}
		return OptionalDouble.empty();
	}

	private static boolean isFullOfWater(LevelChunk chunk, BlockPos pos) {
		BlockState state = chunk.getBlockState(pos);
		FluidState fluid = state.getFluidState();
		return fluid.is(FluidTags.WATER) && (fluid.isSource() || fluid.getHeight(chunk, pos) >= 1)
				&& state.getCollisionShape(chunk, pos).isEmpty();
	}

	/**
	 * Null if it is not loaded. To ask the level itself for a block would keep the land there loaded for as long as
	 * something asks, as an encounter does every tick.
	 */
	private static @Nullable LevelChunk loadedChunk(ServerLevel level, BlockPos pos) {
		return level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()),
				SectionPos.blockToSectionCoord(pos.getZ()));
	}
}
