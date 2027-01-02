package io.github.thecrayonlord.eldritchhorror.entity.ai;

import io.github.thecrayonlord.eldritchhorror.core.ScreecherPosture;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Finds the screecher's ways on foot, and has it stoop, crawl and stand up again on them. Unless it is told to brave
 * fire, it stays clear of it, as the game's own creatures do.
 */
public final class ScreecherNavigation extends GroundPathNavigation {
	/** What a step through lava or fire costs besides its length, so that it goes round where that is not far. */
	private static final float LAVA_COST = 4;
	private static final float FIRE_COST = 2;
	/** How far ahead it bends down, in blocks and in steps of its way. */
	private static final double BEND_AHEAD = 2.5;
	private static final int STEPS_AHEAD = 3;
	/** How far it moves over, at the most, to have room to stand up. */
	private static final double ASIDE_TO_RISE = (ScreecherPosture.STANDING.width() - ScreecherPosture.CRAWLING.width()) / 2
			+ 0.01;
	/** Held up by a wall for so many ticks, it makes itself smaller for a while. */
	private static final int HELD_UP_TICKS = 10;
	private static final int SQUEEZE_TICKS = 20;
	private static final double HARDLY_MOVING = 0.03;

	/** How long it does without another look for a long way through low places, after one that found none. */
	private static final int LONG_WAY_RETRY_TICKS = 40;
	/** How far its prey can be from the end of a long way that it is on, and it still follows that. */
	private static final double LONG_WAY_ASIDE = 2;

	private final ScreecherEntity screecher;
	private final LongWay toPrey = new LongWay();
	private final LongWay toOpenings = new LongWay();
	private Vec3 lastPosition = Vec3.ZERO;
	private int heldUpTicks;
	private int squeezeTicks;

	/** The last long way to one kind of place, and when it last looked for one and found none. */
	private static final class LongWay {
		private @Nullable Path found;
		private int failed = -LONG_WAY_RETRY_TICKS;
	}

	public ScreecherNavigation(ScreecherEntity screecher, Level level) {
		super(screecher, level);
		this.screecher = screecher;
	}

	@Override
	protected PathFinder createPathFinder(int maxVisitedNodes) {
		nodeEvaluator = new ScreecherNodeEvaluator();
		return new PathFinder(nodeEvaluator, maxVisitedNodes);
	}

	/* Planning */

	/** A way to this place, or as near as it can get, through fire and lava too unless it shuns them. */
	public @Nullable Path planTo(BlockPos pos) {
		braveFire();
		return orLongWay(() -> createPath(pos, 0), end -> end.closerThan(pos, LONG_WAY_ASIDE), toPrey, toOpenings);
	}

	/** As {@link #planTo(BlockPos)}, but never looks for a long way. */
	@Nullable Path planNear(BlockPos pos) {
		braveFire();
		return createPath(pos, 0);
	}

	/** A way to the nearest of these places, as {@link #planTo(BlockPos)}. */
	public @Nullable Path planTo(Set<BlockPos> places) {
		braveFire();
		return orLongWay(() -> createPath(places, 0), places::contains, toOpenings, toPrey);
	}

	/**
	 * The game gives up a search after so many places, and as low places are dear, it would sooner look at all the open
	 * land about than go far into a passage. So if this finds no way, it looks once more, farther and with low places as
	 * cheap as any. That takes time, so it does not do it for both kinds of place on one tick, nor while it is on such a
	 * way and that still leads there.
	 */
	private @Nullable Path orLongWay(Supplier<@Nullable Path> search, Predicate<BlockPos> leadsThere, LongWay kind,
			LongWay other) {
		Path path = search.get();
		int now = screecher.tickCount;
		if (path == null || path.canReach() || path == this.path || screecher.room().neverStoops()) {
			return path;
		}
		if (kind.found != null && !isDone() && kind.found.sameAs(this.path) && leadsThere.test(kind.found.getTarget())) {
			return this.path;
		}
		if (now < kind.failed + LONG_WAY_RETRY_TICKS || now == other.failed) {
			return path;
		}
		// Or else the game gives back the way that it is on.
		Path current = this.path;
		this.path = null;
		ScreecherNodeEvaluator evaluator = (ScreecherNodeEvaluator) nodeEvaluator;
		evaluator.setDearLowPlaces(false);
		setRequiredPathLength(screecher.movementSettings().longWay());
		Path longWay = search.get();
		setRequiredPathLength(0);
		evaluator.setDearLowPlaces(true);
		this.path = current;
		if (longWay != null && longWay.canReach()) {
			kind.found = longWay;
			return longWay;
		}
		kind.failed = now;
		return path;
	}

	/** This way, if it has no fire or lava in it, or else one as near to the same place as it gets without going into any. */
	public @Nullable Path clearOfFire(@Nullable Path path, BlockPos pos) {
		if (path == null || !goesThroughFire(path)) {
			return path;
		}
		forbidFire();
		Path current = this.path;
		this.path = null;
		Path clear = createPath(pos, 0);
		this.path = current;
		return clear;
	}

	private static boolean goesThroughFire(Path path) {
		for (int i = 0; i < path.getNodeCount(); i++) {
			PathType type = path.getNode(i).type;
			if (type == PathType.LAVA || type == PathType.FIRE) {
				return true;
			}
		}
		return false;
	}

	private void braveFire() {
		if (screecher.movementSettings().shunsFire()) {
			forbidFire();
			return;
		}
		screecher.setPathfindingMalus(PathType.LAVA, LAVA_COST);
		screecher.setPathfindingMalus(PathType.FIRE, FIRE_COST);
		screecher.setPathfindingMalus(PathType.FIRE_IN_NEIGHBOR, 0);
	}

	/** No way may go through fire any more than through lava. */
	private void forbidFire() {
		shunFire();
		screecher.setPathfindingMalus(PathType.FIRE, PathType.LAVA.getMalus());
	}

	/**
	 * Has every way keep clear of fire and lava as those of the game's own creatures do, until the next that is planned
	 * to a place. They go through fire, but not lava, if there is no other way.
	 */
	public void shunFire() {
		for (PathType type : Set.of(PathType.LAVA, PathType.FIRE, PathType.FIRE_IN_NEIGHBOR)) {
			screecher.setPathfindingMalus(type, type.getMalus());
		}
	}

	/* Going */

	@Override
	public void tick() {
		super.tick();
		if (!screecher.isClimbing()) {
			takePosture();
			aimForRoom();
		}
	}

	/** Bends for what is ahead, and rises where nothing ahead is low and there is room. */
	private void takePosture() {
		ScreecherPosture posture = screecher.posture();
		ScreecherPosture wanted = isDone() ? ScreecherPosture.STANDING : postureAhead();
		if (isHeldUp()) {
			squeezeTicks = SQUEEZE_TICKS;
			wanted = lower(wanted, nextLower(posture));
		} else if (squeezeTicks > 0) {
			squeezeTicks--;
			wanted = lower(wanted, posture);
		}
		if (wanted.compareTo(posture) > 0) {
			screecher.setPosture(wanted);
		} else if (wanted != posture) {
			riseTo(wanted);
		}
	}

	private ScreecherPosture postureAhead() {
		ScreecherPosture wanted = ScreecherPosture.STANDING;
		int next = path.getNextNodeIndex();
		for (int i = next; i < Math.min(next + STEPS_AHEAD, path.getNodeCount()); i++) {
			BlockPos pos = path.getNodePos(i);
			if (i > next && !Vec3.atBottomCenterOf(pos).closerThan(screecher.position(), BEND_AHEAD)) {
				break;
			}
			wanted = lower(wanted, screecher.room().placeIn(pos).map(ScreecherRoom.Place::posture).orElse(screecher.posture()));
		}
		return wanted;
	}

	/** Has it make for the exact spot with room for it in the next step, which need not be the middle of a block. */
	private void aimForRoom() {
		if (isDone()) {
			return;
		}
		screecher.room().placeIn(path.getNextNodePos(), screecher.posture()).ifPresent(place -> screecher.getMoveControl()
				.setWantedPosition(place.feet().x, place.feet().y, place.feet().z, speedModifier));
	}

	/** A plan goes by blocks, so its body can catch on a corner where the lowest posture would pass. */
	private boolean isHeldUp() {
		double moved = screecher.position().subtract(lastPosition).horizontalDistance();
		lastPosition = screecher.position();
		heldUpTicks = !isDone() && screecher.horizontalCollision && moved < HARDLY_MOVING ? heldUpTicks + 1 : 0;
		if (heldUpTicks < HELD_UP_TICKS) {
			return false;
		}
		heldUpTicks = 0;
		return true;
	}

	private ScreecherPosture nextLower(ScreecherPosture posture) {
		return screecher.room().postures().stream().filter(other -> other.compareTo(posture) > 0).findFirst().orElse(posture);
	}

	private static ScreecherPosture lower(ScreecherPosture a, ScreecherPosture b) {
		return a.compareTo(b) > 0 ? a : b;
	}

	/** Takes the tallest posture, up to this one, for which there is room right here. */
	private void riseTo(ScreecherPosture wanted) {
		for (ScreecherPosture posture : screecher.room().postures()) {
			if (posture.compareTo(wanted) < 0 || posture.compareTo(screecher.posture()) >= 0) {
				continue;
			}
			Optional<ScreecherRoom.Place> place = screecher.room().near(screecher.position(), posture, ASIDE_TO_RISE);
			if (place.isPresent()) {
				screecher.setPos(place.get().feet());
				screecher.setPosture(posture);
				return;
			}
		}
	}
}
