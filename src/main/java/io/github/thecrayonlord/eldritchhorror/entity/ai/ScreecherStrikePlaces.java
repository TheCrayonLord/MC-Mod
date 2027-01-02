package io.github.thecrayonlord.eldritchhorror.entity.ai;

import io.github.thecrayonlord.eldritchhorror.core.ScreecherPosture;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One search for the places that the screecher would fit in and from which it could reach a body. There are many to look
 * at, and each takes time, so it looks at a few on every tick.
 */
final class ScreecherStrikePlaces {
	/** How many places it looks at closely in one tick. */
	private static final int PLACES_A_TICK = 30;
	/** How far from the middle of a block its own can be in it, at the most. */
	private static final double ASIDE = 1.5;
	/** How far the body can move before what was found for it is of no more use. */
	private static final double MOVED_AWAY = 2;

	private final ScreecherEntity screecher;
	private final AABB body;
	private final double reach;
	private final Iterator<BlockPos> ahead;
	private final Map<BlockPos, Vec3> found = new HashMap<>();

	ScreecherStrikePlaces(ScreecherEntity screecher, AABB body) {
		this.screecher = screecher;
		this.body = body;
		this.reach = screecher.movementSettings().reach();
		BlockPos center = BlockPos.containing(body.getBottomCenter());
		int far = Mth.ceil(reach) + 1;
		ahead = BlockPos.betweenClosed(center.offset(-far, 1 - far - Mth.ceil(ScreecherPosture.STANDING.height()), -far),
				center.offset(far, far, far)).iterator();
	}

	/** Looks at some more, and tells whether that was all. */
	boolean isDoneAfterMore() {
		int looked = 0;
		while (ahead.hasNext() && looked < PLACES_A_TICK) {
			BlockPos pos = ahead.next();
			// Most are left out here, for next to nothing.
			if (couldReachFrom(pos) && isOnSomething(pos)) {
				looked++;
				screecher.room().placeIn(pos).filter(place -> screecher.canReach(place.feet(), place.posture(), body))
						.ifPresent(place -> found.put(pos.immutable(), place.feet()));
			}
		}
		return !ahead.hasNext();
	}

	/** Whether they have gone too far from where they were when it began. */
	boolean isOutdated(Vec3 feet) {
		return body.getBottomCenter().distanceTo(feet) > MOVED_AWAY;
	}

	/** What it has found so far: the places, with that of its feet in each. */
	Map<BlockPos, Vec3> found() {
		return found;
	}

	private boolean couldReachFrom(BlockPos pos) {
		AABB itself = new AABB(pos).inflate(ASIDE - 0.5, 0, ASIDE - 0.5).expandTowards(0, ScreecherPosture.STANDING.height(), 0);
		return itself.distanceToSqr(body) <= reach * reach;
	}

	private boolean isOnSomething(BlockPos pos) {
		ScreecherRoom room = screecher.room();
		return !room.shapeOf(pos.below()).isEmpty() && !Block.isShapeFullBlock(room.shapeOf(pos));
	}
}
