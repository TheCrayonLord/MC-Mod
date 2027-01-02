package io.github.thecrayonlord.eldritchhorror.entity.ai;

import io.github.thecrayonlord.eldritchhorror.core.ScreecherPosture;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import it.unimi.dsi.fastutil.longs.Long2BooleanMap;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.jspecify.annotations.Nullable;

/**
 * Looks for the screecher's ways as if it were no larger than the smallest gap that it enters, and makes every place
 * dear in which it cannot stand.
 */
final class ScreecherNodeEvaluator extends WalkNodeEvaluator {
	/** What a step through a low place costs besides its length, in steps. */
	private static final float LOW_PLACE_COST = 4;

	private final Long2BooleanMap clearColumns = new Long2BooleanOpenHashMap();
	private final Long2BooleanMap lowPlaces = new Long2BooleanOpenHashMap();
	private @Nullable ScreecherRoom room;
	private boolean stoops;
	private boolean dearLowPlaces = true;
	private List<ScreecherPosture> postures = List.of();

	@Override
	public void prepare(PathNavigationRegion level, Mob entity) {
		super.prepare(level, entity);
		ScreecherEntity screecher = (ScreecherEntity) entity;
		room = screecher.room();
		stoops = !room.neverStoops();
		postures = room.postures();
		if (stoops) {
			entityWidth = 1;
			entityDepth = 1;
			entityHeight = screecher.movementSettings().lowestGap();
		}
	}

	/** Whether low places cost more than others, as they do at first. */
	void setDearLowPlaces(boolean dear) {
		dearLowPlaces = dear;
	}

	@Override
	public void done() {
		clearColumns.clear();
		lowPlaces.clear();
		super.done();
	}

	/** The game takes a block that burns for one that can be walked through, even if it is solid. */
	@Override
	public PathType getPathType(PathfindingContext context, int x, int y, int z) {
		PathType type = super.getPathType(context, x, y, z);
		if (type == PathType.FIRE) {
			BlockPos pos = new BlockPos(x, y, z);
			if (!context.getBlockState(pos).getCollisionShape(context.level(), pos).isEmpty()) {
				return PathType.BLOCKED;
			}
		}
		return type;
	}

	/** It floats on lava as on water, and so can get out of it. */
	@Override
	protected double getFloorLevel(BlockPos pos) {
		return currentContext.level().getFluidState(pos).is(FluidTags.LAVA) ? pos.getY() + 0.5 : super.getFloorLevel(pos);
	}

	@Override
	protected @Nullable Node findAcceptedNode(int x, int y, int z, int jumpSize, double nodeHeight, Direction direction,
			PathType current) {
		Node node = super.findAcceptedNode(x, y, z, jumpSize, nodeHeight, direction, current);
		if (!stoops || node == null || node.costMalus < 0 || canStandIn(node.x, node.y, node.z)) {
			return node;
		}
		if (!isLowPlace(node)) {
			return null;
		}
		if (dearLowPlaces) {
			node.costMalus = Math.max(node.costMalus, LOW_PLACE_COST);
		}
		return node;
	}

	/** Goes by blocks alone, as it is asked for every place on every way that is looked at. */
	private boolean canStandIn(int x, int y, int z) {
		if (!isClearColumn(x, y, z)) {
			return false;
		}
		boolean west = isClearColumn(x - 1, y, z);
		boolean east = isClearColumn(x + 1, y, z);
		boolean north = isClearColumn(x, y, z - 1);
		boolean south = isClearColumn(x, y, z + 1);
		return west && north && isClearColumn(x - 1, y, z - 1) || west && south && isClearColumn(x - 1, y, z + 1)
				|| east && north && isClearColumn(x + 1, y, z - 1) || east && south && isClearColumn(x + 1, y, z + 1);
	}

	private boolean isClearColumn(int x, int y, int z) {
		return clearColumns.computeIfAbsent(BlockPos.asLong(x, y, z), key -> {
			for (int up = 0; up < Mth.ceil(ScreecherPosture.STANDING.height()); up++) {
				if (mob.getPathfindingMalus(getPathType(currentContext, x, y + up, z)) < 0) {
					return false;
				}
			}
			return true;
		});
	}

	private boolean isLowPlace(Node node) {
		return lowPlaces.computeIfAbsent(BlockPos.asLong(node.x, node.y, node.z),
				key -> room.placeIn(node.asBlockPos(), postures.getLast()).isPresent());
	}

	/** Between two places that are both open, and not through a doorway, whose door it would catch on. */
	@Override
	protected boolean isDiagonalValid(Node from, @Nullable Node eastOrWest, @Nullable Node northOrSouth) {
		if (!stoops) {
			return super.isDiagonalValid(from, eastOrWest, northOrSouth);
		}
		return from.type != PathType.DOOR_OPEN && isOpenBeside(from, eastOrWest) && isOpenBeside(from, northOrSouth);
	}

	private static boolean isOpenBeside(Node from, @Nullable Node side) {
		return side != null && side.y <= from.y && side.type != PathType.DOOR_OPEN
				&& (side.y < from.y || side.costMalus >= 0);
	}
}
