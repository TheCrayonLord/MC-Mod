package io.github.thecrayonlord.eldritchhorror.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SpeleothemBlock;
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
		// The feet can be over the next column, and what touches the landing there is one farther.
		if (!isLoadedAround(level, x, z, 2)) {
			return false;
		}
		List<Hit> hits = caughtBy(level, x, y, z, lowest);
		return !hits.isEmpty() && hits.stream().allMatch(hit -> isGoodLanding(level, hit.pos(), x, z));
	}

	/**
	 * The height of the top of what a fall from here would meet: ground, a roof, or the surface of a liquid.
	 * The bottom of the world if there is nothing, or if any of the land under the feet is not loaded.
	 */
	public static double groundHeight(ServerLevel level, double x, double y, double z) {
		if (!isLoadedAround(level, x, z, halfWidth())) {
			return level.getMinY();
		}
		List<Hit> hits = caughtBy(level, x, y, z, level.getMinY());
		return hits.isEmpty() ? level.getMinY() : hits.getFirst().top();
	}

	/** Whether all the land within this many blocks of a spot, to each side, is loaded. */
	private static boolean isLoadedAround(ServerLevel level, double x, double z, double reach) {
		for (int chunkX = chunkAt(x - reach); chunkX <= chunkAt(x + reach); chunkX++) {
			for (int chunkZ = chunkAt(z - reach); chunkZ <= chunkAt(z + reach); chunkZ++) {
				if (!level.hasChunk(chunkX, chunkZ)) {
					return false;
				}
			}
		}
		return true;
	}

	private static int chunkAt(double coordinate) {
		return SectionPos.blockToSectionCoord(Mth.floor(coordinate));
	}

	/** A block that a fall meets, and the height of its top. */
	private record Hit(BlockPos pos, double top) {
	}

	/**
	 * What a player falling from here would come to rest on. Their feet can be over as many as four columns, and
	 * whatever is highest in any of them holds them up: these are all that are that high.
	 */
	private static List<Hit> caughtBy(ServerLevel level, double x, double y, double z, int lowest) {
		double half = halfWidth();
		List<Hit> hits = new ArrayList<>();
		for (int column = Mth.floor(x - half); column <= Mth.floor(x + half); column++) {
			for (int row = Mth.floor(z - half); row <= Mth.floor(z + half); row++) {
				firstMet(level, new BlockPos(column, Mth.floor(y), row), x, z, lowest)
						.ifPresent(pos -> hits.add(new Hit(pos, topOf(level, pos, x, z))));
			}
		}
		double highest = hits.stream().mapToDouble(Hit::top).max().orElse(0);
		return hits.stream().filter(hit -> hit.top() == highest).toList();
	}

	/** The highest block in this column, no higher than this one, that a fall does not pass through. */
	private static Optional<BlockPos> firstMet(ServerLevel level, BlockPos from, double x, double z, int lowest) {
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

	private static double topOf(ServerLevel level, BlockPos pos, double x, double z) {
		BlockState state = level.getBlockState(pos);
		return pos.getY() + (isUnderfoot(level, pos, state, x, z)
				? state.getCollisionShape(level, pos).max(Direction.Axis.Y)
				: state.getFluidState().getHeight(level, pos));
	}

	private static double halfWidth() {
		return EntityTypes.PLAYER.getDimensions().width() / 2;
	}

	/**
	 * Whether any of this block is in the way of a player falling at this spot. A ladder or an open trapdoor at
	 * the side of its block is not, and neither is what has no shape at all.
	 */
	private static boolean isUnderfoot(ServerLevel level, BlockPos pos, BlockState state, double x, double z) {
		double half = halfWidth();
		double dx = x - pos.getX();
		double dz = z - pos.getZ();
		AABB feet = new AABB(dx - half, 0, dz - half, dx + half, 2, dz + half);
		return state.getCollisionShape(level, pos).toAabbs().stream().anyMatch(feet::intersects);
	}

	/** Something to land on or deep enough water, with room above it and nothing harmful about. */
	private static boolean isGoodLanding(ServerLevel level, BlockPos met, double x, double z) {
		BlockPos floor = met;
		if (!isUnderfoot(level, met, level.getBlockState(met), x, z)) {
			if (!isOpenWater(level, met, x, z)) {
				return false;
			}
			// Down to the bed of the water: what is there reaches up through it.
			do {
				floor = floor.below();
			} while (isOpenWater(level, floor, x, z));
			boolean shallow = floor.getY() == met.getY() - 1;
			if (shallow && !isUnderfoot(level, floor, level.getBlockState(floor), x, z)) {
				return false;
			}
		}
		return isOpen(level, met.above()) && isOpen(level, met.above(2)) && !isHarmAbout(level, floor, met);
	}

	/** Water with nothing in it to stand on. */
	private static boolean isOpenWater(ServerLevel level, BlockPos pos, double x, double z) {
		BlockState state = level.getBlockState(pos);
		return state.getFluidState().is(FluidTags.WATER) && !isUnderfoot(level, pos, state, x, z);
	}

	/** Air, or what gives way to a player as air does, such as short grass or a dusting of snow. */
	private static boolean isOpen(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty()
				&& state.getCollisionShape(level, pos).isEmpty();
	}

	/**
	 * Whether anything harmful is in or next to the landing, corners included: from the floor, or the bed of any
	 * water, up to just over the two blocks above what is met.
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
				|| state.is(Blocks.POWDER_SNOW)
				// Pointed dripstone and its like.
				|| state.getBlock() instanceof SpeleothemBlock;
	}
}
