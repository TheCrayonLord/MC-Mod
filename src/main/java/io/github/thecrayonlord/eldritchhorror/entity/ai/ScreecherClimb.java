package io.github.thecrayonlord.eldritchhorror.entity.ai;

import io.github.thecrayonlord.eldritchhorror.core.ScreecherPosture;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One climb of the screecher at a time: to the foot of a wall, straight up it, and over its edge. It looks the whole way
 * over before it sets out, and lets go if something comes in the way after all. Falling does it no harm.
 */
public final class ScreecherClimb {
	/** How far from the wall it keeps its body. */
	private static final double OFF_THE_WALL = 0.05;
	/** How near to the foot of its climb it has to be to begin it. */
	private static final double AT_THE_FOOT = 1;
	private static final double THERE = 0.01;
	/** How many blocks may be missing from a wall, one above another, before it ends there. */
	private static final int LARGEST_HOLE = 4;
	/** How long it may be without getting any further, and how long it then leaves climbing alone, in ticks. */
	private static final int PATIENCE = 40;
	private static final int RETRY_TICKS = 100;
	/** How far from the ledge it can be and still count as no farther than that. */
	private static final double NOOK_DEPTH = 4;
	/** How long it stays away from a ledge that led nowhere, in ticks, if its prey does not go elsewhere before that. */
	private static final int NOOK_TICKS = 600;
	/** As high as the game has any creature hop up in its stride: from a path or soul sand onto a whole block. */
	private static final double HOP = 1.125;
	/** How high a barrier can be, and how many blocks thick, and still be no more than an obstacle on its way. */
	private static final int LOW_BARRIER = 2;
	private static final int THICKEST_BARRIER = 3;

	private enum Stage {
		NONE, TO_THE_FOOT, UP, OVER, BACK_DOWN
	}

	/**
	 * A way up a wall, all of it with room for its body: from the foot straight up in the first posture, and from there
	 * level onto the ledge in the second. The block is the one that its feet are in on the ledge.
	 */
	private record Way(Vec3 foot, Vec3 ledge, BlockPos block, ScreecherPosture climbing, ScreecherPosture onLedge, Direction toWall) {
	}

	/** When it gave up a ledge, and where its prey was then. */
	private record Nook(int since, Vec3 prey) {
	}

	private final ScreecherEntity screecher;
	private Stage stage = Stage.NONE;
	private @Nullable Way way;
	private boolean holding;
	private int ticksWithoutProgress;
	private int notBefore;
	/** The last that it got to the end of. */
	private @Nullable Way climbed;
	private boolean hasStruckFromLedge;
	/** Ledges that it found no way on from and could not strike from. It does not climb to them again for a while. */
	private final Map<BlockPos, Nook> nooks = new HashMap<>();
	private int ticksInNook;
	private int lastTickInNook;

	public ScreecherClimb(ScreecherEntity screecher) {
		this.screecher = screecher;
	}

	private Level level() {
		return screecher.level();
	}

	private ScreecherRoom room() {
		return screecher.room();
	}

	/** From setting out for the wall until it is over the edge. */
	public boolean isUnderWay() {
		return stage != Stage.NONE;
	}

	/** Whether it hangs on the wall or is going over its edge, and does not fall. */
	public boolean isOnWall() {
		return stage == Stage.UP || stage == Stage.OVER;
	}

	private void enter(Stage next) {
		stage = next;
		ticksWithoutProgress = 0;
		screecher.setClimbing(isOnWall());
	}

	/** To be called on every tick. A ledge that led nowhere may lead to where its prey is now. */
	public void noticePreyAt(Vec3 prey) {
		double reach = screecher.movementSettings().reach();
		nooks.values().removeIf(nook -> screecher.tickCount - nook.since() >= NOOK_TICKS
				|| nook.prey().distanceTo(prey) > reach);
	}

	/** To be called when it strikes: if it does so from where its last climb took it, that was no dead end. */
	public void noticeStrike() {
		hasStruckFromLedge |= climbed != null && isNearLedge();
	}

	private boolean isNearLedge() {
		return climbed.ledge().distanceTo(screecher.position()) <= NOOK_DEPTH;
	}

	/** Sets out to climb the first wall on the straight way to this place. Does nothing and says so if there is no way up one. */
	public boolean begin(Vec3 prey) {
		return begin(prey, false);
	}

	/** As {@link #begin(Vec3)}, but only over something low that it can get down from on the far side. */
	public boolean beginOverBarrier(Vec3 prey) {
		return begin(prey, true);
	}

	private boolean begin(Vec3 prey, boolean onlyBarriers) {
		if (screecher.movementSettings().climbHeight() <= 0 || screecher.tickCount < notBefore) {
			return false;
		}
		Optional<Way> found = firstWallTowards(prey, onlyBarriers);
		if (found.isEmpty()) {
			return false;
		}
		ScreecherNavigation navigation = screecher.getNavigation();
		Path toFoot = navigation.planNear(BlockPos.containing(found.get().foot()));
		if (toFoot == null || !toFoot.canReach()) {
			return false;
		}
		way = found.get();
		navigation.moveTo(toFoot, 1);
		enter(Stage.TO_THE_FOOT);
		return true;
	}

	/** Lets go of the wall, if it is on one. */
	public void stop() {
		if (isUnderWay()) {
			enter(Stage.NONE);
			way = null;
		}
	}

	private void giveUp() {
		notBefore = screecher.tickCount + RETRY_TICKS;
		stop();
	}

	/** Whether this place is still behind the wall that it is on. Before it is on one it can as well look again. */
	public boolean leadsTowards(Vec3 prey) {
		Vec3 line = prey.subtract(screecher.position());
		return isOnWall() && line.x * way.toWall().getStepX() + line.z * way.toWall().getStepZ() > 0;
	}

	/**
	 * To be called while it can get no farther, on foot or by another climb. If it is still where its last climb took it
	 * after a while, it goes back down.
	 */
	public boolean leavesNook(Vec3 prey) {
		int now = screecher.tickCount;
		if (climbed == null || now < notBefore || !isNearLedge()) {
			return false;
		}
		ticksInNook = now - lastTickInNook > PATIENCE ? 0 : ticksInNook + now - lastTickInNook;
		lastTickInNook = now;
		if (ticksInNook < PATIENCE) {
			return false;
		}
		if (!hasStruckFromLedge) {
			nooks.put(climbed.block(), new Nook(now, prey));
		}
		way = climbed;
		climbed = null;
		screecher.getNavigation().moveTo(screecher.getNavigation().planNear(BlockPos.containing(way.foot())), 1);
		enter(Stage.BACK_DOWN);
		return true;
	}

	/** To be called on every tick of a climb that is under way. While it holds on, it stays where it is on the wall. */
	public void tick(boolean holdOn) {
		holding = holdOn;
		if (stage == Stage.BACK_DOWN) {
			boolean isDown = screecher.onGround() && screecher.getY() < way.ledge().y - AT_THE_FOOT;
			if (isDown || screecher.getNavigation().isDone() && ++ticksWithoutProgress > PATIENCE) {
				stop();
			}
			return;
		}
		if (stage != Stage.TO_THE_FOOT) {
			return;
		}
		Vec3 foot = way.foot();
		if (horizontalDistance(foot) < AT_THE_FOOT && Math.abs(foot.y - screecher.getY()) < AT_THE_FOOT) {
			screecher.getNavigation().stop();
			if (!room().fits(foot, way.climbing())) {
				giveUp();
				return;
			}
			if (way.climbing().compareTo(screecher.posture()) > 0) {
				screecher.setPosture(way.climbing());
			}
			enter(Stage.UP);
		} else if (screecher.getNavigation().isDone() && ++ticksWithoutProgress > PATIENCE) {
			giveUp();
		}
	}

	/** Moves it on the wall, in place of the game's own movement. */
	public void move() {
		screecher.resetFallDistance();
		screecher.setDeltaMovement(Vec3.ZERO);
		screecher.setYRot(way.toWall().toYRot());
		if (!hasHold()) {
			stop();
			return;
		}
		if (holding) {
			return;
		}
		Vec3 before = screecher.position();
		Vec3 aim = stage == Stage.UP ? way.foot() : way.ledge();
		if (horizontalDistance(aim) > THERE) {
			go(new Vec3(aim.x - before.x, 0, aim.z - before.z));
		} else if (stage == Stage.UP) {
			if (screecher.posture() != way.climbing()) {
				if (!room().fits(before, way.climbing())) {
					giveUp();
					return;
				}
				screecher.setPosture(way.climbing());
			}
			go(new Vec3(0, way.ledge().y + OFF_THE_WALL - before.y, 0));
		}
		boolean moved = screecher.position().distanceToSqr(before) > THERE * THERE;
		ticksWithoutProgress = moved ? 0 : ticksWithoutProgress + 1;
		if (stage == Stage.UP && screecher.getY() >= way.ledge().y) {
			if (way.onLedge().compareTo(screecher.posture()) > 0) {
				screecher.setPosture(way.onLedge());
			}
			enter(Stage.OVER);
		} else if (stage == Stage.OVER && horizontalDistance(aim) <= THERE) {
			climbed = way;
			hasStruckFromLedge = false;
			stop();
		} else if (ticksWithoutProgress > PATIENCE) {
			giveUp();
		}
	}

	/** Whether there still is a wall beside it, or a ledge to go onto. */
	private boolean hasHold() {
		if (stage == Stage.OVER) {
			return isSolid(way.block().below());
		}
		int highest = Mth.floor(screecher.getY() + Math.max(way.climbing().height(), LARGEST_HOLE + 1));
		for (int y = Mth.floor(screecher.getY()) - 1; y <= highest; y++) {
			if (isSolid(way.block().atY(y))) {
				return true;
			}
		}
		return false;
	}

	private void go(Vec3 way) {
		double speed = screecher.movementSettings().climbSpeed();
		double length = way.length();
		screecher.move(MoverType.SELF, length > speed ? way.scale(speed / length) : way);
		screecher.setDeltaMovement(Vec3.ZERO);
	}

	private double horizontalDistance(Vec3 place) {
		return place.subtract(screecher.position()).horizontalDistance();
	}

	/* Looking for a way up */

	/** Where the line to its prey has got to. */
	private static final class Front {
		private BlockPos last;

		private Front(BlockPos last) {
			this.last = last;
		}
	}

	/** Follows the lie of the land on the straight line to its prey, and stops at the first wall that it cannot pass or climb. */
	private Optional<Way> firstWallTowards(Vec3 prey, boolean onlyBarriers) {
		Vec3 from = screecher.position();
		Vec3 line = new Vec3(prey.x - from.x, 0, prey.z - from.z);
		if (line.lengthSqr() < THERE * THERE) {
			return Optional.empty();
		}
		// A player can lean out over the edge of what they stand on, so it looks a little beyond them.
		Vec3 start = new Vec3(from.x, 0.5, from.z);
		Vec3 end = start.add(line).add(line.normalize());
		return BlockGetter.traverseBlocks(start, end, new Front(screecher.blockPosition()), (front, column) -> {
			BlockPos next = new BlockPos(column.getX(), front.last.getY(), column.getZ());
			if (next.equals(front.last)) {
				return null;
			}
			if (!level().isLoaded(next)) {
				return Optional.empty();
			}
			boolean low = isSolid(next);
			boolean high = isSolidAbove(next);
			// A fence is one block, but too high for a step.
			boolean fence = low && !isStep(front.last, next.getY() + room().shapeOf(next).max(Direction.Axis.Y));
			if (high || fence || low && isSolid(next.above(Mth.ceil(ScreecherPosture.STANDING.height())))) {
				Optional<Way> up = wayUp(front.last, next, prey, onlyBarriers);
				if (up.isPresent()) {
					return up;
				}
			}
			if (fence || low && isSolid(next.above())) {
				return Optional.empty();
			}
			front.last = low ? next.above() : surfaceIn(next);
			return null;
		}, front -> Optional.empty());
	}

	private boolean isStep(BlockPos foot, double top) {
		return top - room().floorOf(foot) <= Math.max(HOP, screecher.maxUpStep());
	}

	private boolean isSolid(BlockPos pos) {
		return !room().shapeOf(pos).isEmpty();
	}

	/** Whether there is anything above this block that is in the way of its body as it stands. */
	private boolean isSolidAbove(BlockPos pos) {
		for (int up = 1; up < ScreecherPosture.STANDING.height(); up++) {
			if (isSolid(pos.above(up))) {
				return true;
			}
		}
		return false;
	}

	/** The surface of the ground or the water below this block, or of the water that it is in. */
	private BlockPos surfaceIn(BlockPos pos) {
		BlockPos.MutableBlockPos surface = pos.mutable();
		while (room().isFluid(surface) && room().isFluid(surface.above())) {
			surface.move(Direction.UP);
		}
		int lowest = Math.max(pos.getY() - screecher.getMaxFallDistance(), level().getMinY());
		while (surface.getY() > lowest && !room().isFluid(surface) && !isSolid(surface.below())) {
			surface.move(Direction.DOWN);
		}
		return surface.immutable();
	}

	private Optional<Way> wayUp(BlockPos foot, BlockPos wall, Vec3 prey, boolean onlyBarriers) {
		Direction toWall = Direction.getNearest(wall.getX() - foot.getX(), 0, wall.getZ() - foot.getZ(), Direction.NORTH);
		return room().postures().stream().flatMap(posture -> wayUp(foot, wall, toWall, posture, prey, onlyBarriers).stream())
				.findFirst();
	}

	/**
	 * The lowest ledge that is as high as its prey, or else the highest. Anything that juts out over its body ends the
	 * search.
	 */
	private Optional<Way> wayUp(BlockPos foot, BlockPos wall, Direction toWall, ScreecherPosture posture, Vec3 prey,
			boolean onlyBarriers) {
		double distance = 0.5 + posture.width() / 2 + OFF_THE_WALL;
		Vec3 start = new Vec3(wall.getX() + 0.5 - toWall.getStepX() * distance, room().floorOf(foot),
				wall.getZ() + 0.5 - toWall.getStepZ() * distance);
		if (!room().fits(start, posture)) {
			return Optional.empty();
		}
		Optional<Way> best = Optional.empty();
		double clear = start.y;
		int hole = 0;
		for (int up = 1; up <= screecher.movementSettings().climbHeight(); up++) {
			BlockPos ledge = wall.atY(foot.getY() + up);
			hole = isSolid(ledge.below()) ? 0 : hole + 1;
			if (hole > LARGEST_HOLE) {
				break;
			}
			if (hole > 0) {
				continue;
			}
			double floor = room().floorOf(ledge);
			if (isStep(foot, floor)) {
				continue;
			}
			if (onlyBarriers && floor - foot.getY() > LOW_BARRIER) {
				break;
			}
			AABB body = bodyAt(start, posture).setMaxY(floor + OFF_THE_WALL + posture.height()).setMinY(clear);
			if (!room().isFree(body)) {
				break;
			}
			clear = floor;
			if (nooks.containsKey(ledge) || onlyBarriers && !hasFarSide(ledge, toWall, prey)) {
				continue;
			}
			Optional<Way> over = overTheEdge(start, ledge, toWall, posture);
			if (over.isPresent()) {
				best = over;
				if (ledge.getY() >= Mth.floor(prey.y)) {
					break;
				}
			}
		}
		return best;
	}

	/** Whether it could get down from this ledge and stand there, beyond the wall but not beyond its prey. */
	private boolean hasFarSide(BlockPos ledge, Direction toWall, Vec3 prey) {
		for (int thick = 1; thick <= THICKEST_BARRIER; thick++) {
			BlockPos over = ledge.relative(toWall, thick);
			Vec3 on = prey.subtract(Vec3.atCenterOf(over));
			if (!level().isLoaded(over) || on.x * toWall.getStepX() + on.z * toWall.getStepZ() < -0.5) {
				return false;
			}
			BlockPos below = isSolid(over) ? over : surfaceIn(over);
			if (below.getY() < ledge.getY()) {
				return room().placeIn(below).isPresent();
			}
		}
		return false;
	}

	private static AABB bodyAt(Vec3 feet, ScreecherPosture posture) {
		double half = posture.width() / 2;
		return new AABB(feet.x - half, feet.y, feet.z - half, feet.x + half, feet.y + posture.height(), feet.z + half);
	}

	/** A hole in the wall counts as a ledge only if it leads on. */
	private Optional<Way> overTheEdge(Vec3 start, BlockPos ledge, Direction toWall, ScreecherPosture climbing) {
		for (ScreecherPosture posture : room().postures()) {
			if (posture.compareTo(climbing) < 0
					|| posture.isLow() && room().placeIn(ledge.relative(toWall), posture).isEmpty()) {
				continue;
			}
			Optional<Vec3> place = room().placeIn(ledge, posture).map(ScreecherRoom.Place::feet)
					.filter(feet -> room().fitsBetween(new Vec3(start.x, feet.y, start.z), feet, posture));
			if (place.isPresent()) {
				return Optional.of(new Way(start, place.get(), ledge, climbing, posture, toWall));
			}
		}
		return Optional.empty();
	}
}
