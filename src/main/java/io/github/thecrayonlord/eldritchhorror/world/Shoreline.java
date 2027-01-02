package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Tells coasts and riverbanks from ponds, wells and indoor pools, and finds where Deep Ones come ashore.
 * Land that is not loaded is never loaded to look, and counts as no water and no ground.
 *
 * <p>Water counts only where it is the topmost thing in its column, still, and with no block standing in it.
 * So neither water under any kind of roof nor what runs from a fountain does, and a flooded mine is only as
 * large as the hole over it.
 */
public final class Shoreline {
	/**
	 * No more than this many blocks are looked at to measure one body of water. Each block of it has four beside
	 * it to look at, so this is twice what the largest size that can be asked for needs.
	 */
	private static final int MAX_LOOKED_AT = 8192;
	/* These shape the search for a way out, and are not balance numbers. */
	/** At how many places, at most, one search looks for a way out. They are picked at random. */
	private static final int MOST_PLACES = 1000;
	/**
	 * How far beyond half the least width of the water the land may be from where one comes up, and how far over
	 * that there must be a way on, in blocks.
	 */
	private static final int SWIM = 4;
	private static final int WALK = 6;
	/** How far to either side of the straight way, in degrees, it may come ashore. */
	private static final List<Integer> ASIDE = List.of(0, 20, -20, 40, -40);
	/** The top of still water in its block. */
	private static final double WATER_TOP = 8 / 9.0;
	/** The highest bank that one gets out over, above the water, and the highest step up and down on land, in blocks. */
	private static final double HIGHEST_BANK = 0.5;
	private static final double HIGHEST_STEP = 1;
	private static final double DEEPEST_STEP = 3;

	private Shoreline() {
	}

	/** Whether this is surface water at least two blocks deep that is part of a coast or riverbank. */
	public static boolean isShoreWater(ServerLevel level, BlockPos surfaceWater, HorrorConfig c) {
		return isSurfaceWater(level, surfaceWater) && isDeep(level, surfaceWater)
				&& new Bodies(level, c.deepOne().minWaterSize()).isLarge(surfaceWater);
	}

	/** Whether there is shore water within the distance at which a player can be raided. */
	public static boolean isNear(ServerLevel level, Vec3 pos, HorrorConfig c) {
		return findNearest(level, pos, c).isPresent();
	}

	/** The nearest shore water within the distance at which a player can be raided. */
	public static Optional<BlockPos> findNearest(ServerLevel level, Vec3 pos, HorrorConfig c) {
		Bodies bodies = new Bodies(level, c.deepOne().minWaterSize());
		BlockPos center = BlockPos.containing(pos);
		BlockPos nearest = null;
		double reach = c.deepOne().shoreDistance();
		for (BlockPos column : BlockPos.spiralAround(center, c.deepOne().shoreDistance(), Direction.EAST, Direction.SOUTH)) {
			int ring = Math.max(Math.abs(column.getX() - center.getX()), Math.abs(column.getZ() - center.getZ()));
			if (ring - 1 > reach) {
				break;
			}
			Optional<BlockPos> surface = surfaceWaterAt(level, column);
			if (surface.isEmpty()) {
				continue;
			}
			double distance = Vec3.atCenterOf(surface.get()).distanceTo(pos);
			if (distance <= reach && isDeep(level, surface.get()) && bodies.isLarge(surface.get())) {
				nearest = surface.get();
				reach = distance;
			}
		}
		return Optional.ofNullable(nearest);
	}

	/**
	 * Whether there is surface water, however shallow, within this distance that is part of a level square this wide.
	 * The rest of the square may be farther off.
	 */
	public static boolean isPoolNear(ServerLevel level, Vec3 pos, int distance, int width) {
		BlockPos center = BlockPos.containing(pos);
		for (BlockPos column : BlockPos.betweenClosed(center.offset(-distance, 0, -distance),
				center.offset(distance, 0, distance))) {
			Optional<BlockPos> surface = surfaceWaterAt(level, column);
			if (surface.isPresent() && Vec3.atCenterOf(surface.get()).closerThan(pos, distance)
					&& isPartOfPool(level, surface.get(), width)) {
				return true;
			}
		}
		return false;
	}

	/** Whether some square this wide with this block in it is all surface water. */
	private static boolean isPartOfPool(ServerLevel level, BlockPos surface, int width) {
		for (BlockPos corner : BlockPos.betweenClosed(surface.offset(1 - width, 0, 1 - width), surface)) {
			if (BlockPos.betweenClosedStream(corner, corner.offset(width - 1, 0, width - 1))
					.allMatch(pos -> isSurfaceWater(level, pos))) {
				return true;
			}
		}
		return false;
	}

	/** The surface right over this place, where that is water open to the sky and at least two blocks deep. */
	public static Optional<BlockPos> surfaceOver(ServerLevel level, BlockPos pos) {
		return surfaceWaterAt(level, pos).filter(surface -> isDeep(level, surface));
	}

	/**
	 * A random place in shore water, at the distance from this spot at which Deep Ones appear, from which one
	 * can soon walk ashore towards the spot. It is in the middle of a square of such water of the least width
	 * that is asked for.
	 *
	 * <p>This is costly, so call it when a raid is due and not every tick. It looks at every column of land within
	 * the farthest distance, some 6,500 with the default settings and 37,000 with the largest, and round up to
	 * {@value #MOST_PLACES} of those with water for a way out, at up to some 60 blocks each. With much water and
	 * no way out that comes to some 10 milliseconds with the default settings.
	 */
	public static Optional<BlockPos> findEntry(ServerLevel level, Vec3 near, HorrorConfig c, RandomSource random) {
		Bodies bodies = new Bodies(level, c.deepOne().minWaterSize());
		BlockPos center = BlockPos.containing(near);
		int reach = c.deepOne().spawnMaxDistance();
		List<BlockPos> columns = Util.toShuffledList(
				BlockPos.betweenClosedStream(center.offset(-reach, 0, -reach), center.offset(reach, 0, reach))
						.map(BlockPos::immutable), random);
		return columns.stream()
				.flatMap(column -> surfaceWaterAt(level, column).stream())
				.filter(surface -> isBetween(Vec3.atCenterOf(surface).distanceTo(near), c))
				.filter(surface -> isDeep(level, surface) && level.getWorldBorder().isWithinBounds(surface))
				.filter(surface -> isInWideWater(level, surface, c.deepOne().minWaterWidth()))
				.limit(MOST_PLACES)
				.filter(surface -> hasWayOut(level, surface, near, SWIM + c.deepOne().minWaterWidth() / 2))
				.filter(bodies::isLarge)
				.findFirst();
	}

	private static boolean isBetween(double distance, HorrorConfig c) {
		return distance >= c.deepOne().spawnMinDistance() && distance <= c.deepOne().spawnMaxDistance();
	}

	/* Water */

	private static Optional<BlockPos> surfaceWaterAt(ServerLevel level, BlockPos column) {
		BlockPos top = column.atY(level.getHeight(Heightmap.Types.WORLD_SURFACE, column.getX(), column.getZ()) - 1);
		return isSurfaceWater(level, top) ? Optional.of(top) : Optional.empty();
	}

	/**
	 * Whether this is still water with nothing but air above it, up to the sky. That goes by the height of the
	 * land and not by light, which water dims and which takes time to follow a change.
	 */
	private static boolean isSurfaceWater(ServerLevel level, BlockPos pos) {
		return isLoaded(level, pos)
				&& level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ()) == pos.getY() + 1
				&& isOpenWater(level, pos) && level.getFluidState(pos).isSource();
	}

	/** To be asked only of surface water. */
	private static boolean isDeep(ServerLevel level, BlockPos surface) {
		return isOpenWater(level, surface.below());
	}

	/** Whether this is the middle of a square this wide that is all deep surface water. */
	private static boolean isInWideWater(ServerLevel level, BlockPos surface, int width) {
		int before = (width - 1) / 2;
		int after = width / 2;
		for (BlockPos pos : BlockPos.betweenClosed(surface.offset(-before, 0, -before), surface.offset(after, 0, after))) {
			if (!isSurfaceWater(level, pos) || !isDeep(level, pos)) {
				return false;
			}
		}
		return true;
	}

	private static boolean isOpenWater(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		FluidState fluid = state.getFluidState();
		return fluid.is(FluidTags.WATER) && state.getCollisionShape(level, pos).isEmpty();
	}

	private static boolean isLoaded(ServerLevel level, BlockPos pos) {
		return level.hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
	}

	/** Measures bodies of water, and remembers which was which, so that none is measured twice in one search. */
	private static final class Bodies {
		private final ServerLevel level;
		private final int enough;
		private final LongSet inLarge = new LongOpenHashSet();
		private final LongSet inSmall = new LongOpenHashSet();

		private Bodies(ServerLevel level, int enough) {
			this.level = level;
			this.enough = enough;
		}

		/** Whether the body that this surface water is part of is large enough for a coast. */
		private boolean isLarge(BlockPos surface) {
			if (inLarge.contains(surface.asLong())) {
				return true;
			}
			if (inSmall.contains(surface.asLong())) {
				return false;
			}
			LongSet found = new LongOpenHashSet();
			LongArrayFIFOQueue toLookAround = new LongArrayFIFOQueue();
			found.add(surface.asLong());
			toLookAround.enqueue(surface.asLong());
			int lookedAt = 0;
			while (!toLookAround.isEmpty() && found.size() < enough && lookedAt < MAX_LOOKED_AT) {
				BlockPos from = BlockPos.of(toLookAround.dequeueLong());
				for (Direction direction : Direction.Plane.HORIZONTAL) {
					BlockPos next = from.relative(direction);
					lookedAt++;
					if (!found.contains(next.asLong()) && isSurfaceWater(level, next)) {
						found.add(next.asLong());
						toLookAround.enqueue(next.asLong());
					}
				}
			}
			boolean large = found.size() >= enough;
			(large ? inLarge : inSmall).addAll(found);
			return large;
		}
	}

	/* The way out */

	private static boolean hasWayOut(ServerLevel level, BlockPos surface, Vec3 near, int swim) {
		Vec3 from = Vec3.atCenterOf(surface);
		Vec3 straight = towards(from, near);
		return ASIDE.stream().anyMatch(degrees -> leadsAshore(level, from,
				straight.yRot((float) Math.toRadians(degrees)), near, swim));
	}

	private static Vec3 towards(Vec3 from, Vec3 to) {
		return to.subtract(from).horizontal().normalize();
	}

	/** Whether going this way from surface water leads through open water to a low bank, with a way on from there. */
	private static boolean leadsAshore(ServerLevel level, Vec3 from, Vec3 way, Vec3 near, int swim) {
		Vec3 bank = from.add(way);
		for (int swum = 1; swum < swim && isSurfaceWater(level, BlockPos.containing(bank)); swum++) {
			bank = bank.add(way);
		}
		// Straight on from there, so that the strip between the water and a wall round it does not pass for a way.
		Vec3 on = towards(bank, near);
		double feet = Mth.floor(from.y) + WATER_TOP;
		for (int walked = 0; walked < WALK; walked++) {
			OptionalDouble ground = groundAt(level, BlockPos.containing(bank.add(on.scale(walked))));
			double highest = walked == 0 ? HIGHEST_BANK : HIGHEST_STEP;
			if (ground.isEmpty() || ground.getAsDouble() - feet > highest || feet - ground.getAsDouble() > DEEPEST_STEP) {
				return false;
			}
			feet = ground.getAsDouble();
		}
		return true;
	}

	/** The height of the ground in this column. Leaves do not count, and there is none where there is water or lava. */
	private static OptionalDouble groundAt(ServerLevel level, BlockPos column) {
		if (!isLoaded(level, column)) {
			return OptionalDouble.empty();
		}
		BlockPos top = column.atY(
				level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()) - 1);
		BlockState state = level.getBlockState(top);
		VoxelShape shape = state.getCollisionShape(level, top);
		return shape.isEmpty() || !state.getFluidState().isEmpty() ? OptionalDouble.empty()
				: OptionalDouble.of(top.getY() + shape.max(Direction.Axis.Y));
	}
}
