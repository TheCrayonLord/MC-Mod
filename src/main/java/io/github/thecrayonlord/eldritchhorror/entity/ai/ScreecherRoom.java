package io.github.thecrayonlord.eldritchhorror.entity.ai;

import io.github.thecrayonlord.eldritchhorror.core.ScreecherPosture;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Where the screecher's body fits, in which posture. It changes nothing. */
public final class ScreecherRoom {
	/** So little that it only makes up for rounding. */
	private static final double TOUCHING = 1e-5;
	/** What lies on a floor is no higher than this. Anything higher in the same block stands at its side. */
	private static final double HIGHEST_LITTER = 0.5;
	/** Standing, it is wider than a block: where there is a wall at its side, it stands between two. */
	private static final double ASIDE_STANDING = 0.5;
	/** Bent low, it moves over by this much to get past a door that stands open. */
	private static final double ASIDE_LOW = 0.1;
	/** The ways to move over, those that are least out of the way first. */
	private static final int[][] SIDES = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

	/** A place for its feet, and how it holds itself there. */
	public record Place(Vec3 feet, ScreecherPosture posture) {
	}

	private final ScreecherEntity screecher;

	public ScreecherRoom(ScreecherEntity screecher) {
		this.screecher = screecher;
	}

	private Level level() {
		return screecher.level();
	}

	private int lowestGap() {
		return screecher.movementSettings().lowestGap();
	}

	/** Whether it only ever stands. It then goes by the places between two blocks, being wider than one. */
	boolean neverStoops() {
		return lowestGap() >= ScreecherPosture.STANDING_GAP;
	}

	/** The postures that it takes at all, from the tallest to the lowest. */
	List<ScreecherPosture> postures() {
		return Arrays.stream(ScreecherPosture.values())
				.filter(posture -> posture.roomNeeded(lowestGap()) < Double.POSITIVE_INFINITY).toList();
	}

	private AABB body(Vec3 feet, ScreecherPosture posture) {
		double half = posture.width() / 2;
		return new AABB(feet.x - half, feet.y, feet.z - half, feet.x + half, feet.y + posture.roomNeeded(lowestGap()),
				feet.z + half);
	}

	/** Whether nothing is in the way of its body here. */
	boolean fits(Vec3 feet, ScreecherPosture posture) {
		return isFree(body(feet, posture));
	}

	/** Whether its body can go from one of these to the other along the floor. */
	boolean fitsBetween(Vec3 from, Vec3 to, ScreecherPosture posture) {
		return isFree(body(from, posture).minmax(body(to, posture)));
	}

	boolean isFree(AABB box) {
		return level().noBlockCollision(screecher, box.deflate(TOUCHING));
	}

	/** What is solid to it in this block. Land that is not loaded is all solid, and stays unloaded. */
	VoxelShape shapeOf(BlockPos pos) {
		if (!level().isLoaded(pos)) {
			return Shapes.block();
		}
		return level().getBlockState(pos).getCollisionShape(level(), pos, CollisionContext.of(screecher));
	}

	boolean isFluid(BlockPos pos) {
		return level().isLoaded(pos) && !level().getFluidState(pos).isEmpty();
	}

	/**
	 * The height of its feet in this block: on what is below or lies in it, whichever reaches higher, or afloat. A fence
	 * goes up through what lies on it.
	 */
	double floorOf(BlockPos pos) {
		if (isFluid(pos)) {
			return pos.getY();
		}
		VoxelShape below = shapeOf(pos.below());
		double floor = below.isEmpty() ? pos.getY() : pos.getY() - 1 + below.max(Direction.Axis.Y);
		VoxelShape litter = shapeOf(pos);
		if (!litter.isEmpty() && litter.max(Direction.Axis.Y) <= HIGHEST_LITTER) {
			return Math.max(floor, pos.getY() + litter.max(Direction.Axis.Y));
		}
		return floor;
	}

	/** The place in this block that it takes up in the tallest posture that fits there, if any does. */
	public Optional<Place> placeIn(BlockPos pos) {
		return postures().stream().flatMap(posture -> placeIn(pos, posture).stream()).findFirst();
	}

	Optional<Place> placeIn(BlockPos pos, ScreecherPosture posture) {
		if (!level().isLoaded(pos)) {
			return Optional.empty();
		}
		double floor = floorOf(pos);
		if (neverStoops()) {
			Vec3 corner = new Vec3(pos.getX() + 1, floor, pos.getZ() + 1);
			return fits(corner, posture) ? Optional.of(new Place(corner, posture)) : Optional.empty();
		}
		return near(new Vec3(pos.getX() + 0.5, floor, pos.getZ() + 0.5), posture,
				posture.isLow() ? ASIDE_LOW : ASIDE_STANDING);
	}

	/** The place nearest to this one in which its body is free, if it need not move over by more than so much. */
	Optional<Place> near(Vec3 feet, ScreecherPosture posture, double aside) {
		for (int[] side : SIDES) {
			Vec3 moved = feet.add(side[0] * aside, 0, side[1] * aside);
			if (fits(moved, posture)) {
				return Optional.of(new Place(moved, posture));
			}
		}
		return Optional.empty();
	}
}
