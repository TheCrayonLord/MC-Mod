package io.github.thecrayonlord.eldritchhorror.entity.ai;

import io.github.thecrayonlord.eldritchhorror.core.ScreecherPosture;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import io.github.thecrayonlord.eldritchhorror.world.NightTracker;
import java.util.EnumSet;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Goes to its quarry, or to where it can reach in at them. If no way on foot leads there, it goes as near as it can get
 * and climbs from there, or else waits.
 */
public final class ScreecherHunt extends Goal {
	private static final int TICKS_PER_SECOND = 20;
	/** How often it thinks again about where to go. */
	private static final int REPATH_TICKS = 10;
	/** So near to the end of a way that it need not be followed any more. */
	private static final double AT_THE_END = 2;
	/** How many blocks above the ground a player can be and still be taken to stand there. */
	private static final int HIGHEST_JUMP = 2;

	private final ScreecherEntity screecher;
	private final ScreecherClimb climb;
	private int untilRepath;
	private int untilStrike;
	/** The exact place to stand to reach in, as following a path only brings it near. */
	private @Nullable Vec3 opening;
	/** The search for places to reach in from that is going on, and what the last that came to an end has found. */
	private @Nullable ScreecherStrikePlaces search;
	private @Nullable Map<BlockPos, Vec3> places;
	/** Where its quarry was when it set out to climb to them, or last turned out to be still beyond the wall. */
	private Vec3 climbedFor = Vec3.ZERO;

	public ScreecherHunt(ScreecherEntity screecher, ScreecherClimb climb) {
		this.screecher = screecher;
		this.climb = climb;
		setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
	}

	@Override
	public boolean canUse() {
		return screecher.isHunting();
	}

	@Override
	public boolean requiresUpdateEveryTick() {
		return true;
	}

	@Override
	public void tick() {
		// Goals are only chosen afresh every second tick, so the hunt may already be over.
		if (!canUse()) {
			return;
		}
		ServerPlayer quarry = screecher.quarry();
		Vec3 noticed = screecher.quarryLastNoticed();
		untilStrike--;
		untilRepath--;
		screecher.getLookControl().setLookAt(noticed.add(0, quarry.getEyeHeight(), 0));
		boolean inReach = screecher.canStrike(quarry);
		if (climb.isUnderWay()) {
			reconsiderClimb(noticed);
		}
		if (climb.isUnderWay()) {
			climb.tick(inReach);
		}
		if (inReach) {
			if (!climb.isOnWall()) {
				climb.stop();
				screecher.getNavigation().stop();
			}
			untilRepath = 0;
			if (untilStrike <= 0) {
				untilStrike = Mth.ceil(screecher.movementSettings().attackSeconds() * TICKS_PER_SECOND);
				screecher.strike((ServerLevel) screecher.level(), quarry);
			}
		} else if (!climb.isUnderWay()) {
			if (search != null && search.isDoneAfterMore()) {
				if (places == null) {
					// It has waited for this.
					untilRepath = 0;
				}
				places = search.found();
				search = null;
			}
			if (untilRepath <= 0) {
				untilRepath = REPATH_TICKS;
				approach(quarry, noticed);
			} else if (opening != null && screecher.getNavigation().isDone()) {
				screecher.getMoveControl().setWantedPosition(opening.x, opening.y, opening.z, 1);
			}
		}
	}

	/**
	 * It lets go if they are down from where they were, or have gone elsewhere and this wall is no longer on the way.
	 * While it still is, it climbs on, or else they could shake it off by running about above it.
	 */
	private void reconsiderClimb(Vec3 noticed) {
		double reach = screecher.movementSettings().reach();
		if (noticed.y < climbedFor.y - reach) {
			climb.stop();
		} else if (noticed.subtract(climbedFor).horizontalDistance() > reach) {
			if (climb.leadsTowards(noticed)) {
				climbedFor = noticed;
			} else {
				climb.stop();
			}
		}
	}

	private void approach(ServerPlayer quarry, Vec3 noticed) {
		opening = null;
		ScreecherNavigation navigation = screecher.getNavigation();
		BlockPos prey = whatHoldsUp(quarry, noticed);
		Path direct = navigation.planTo(prey);
		if (leadsTo(direct, noticed)) {
			search = null;
			places = null;
		} else {
			if (places != null) {
				Path toOpening = navigation.planTo(places.keySet());
				if (toOpening != null && toOpening.canReach()) {
					opening = places.get(toOpening.getTarget());
					navigation.moveTo(toOpening, 1);
					searchAgain(quarry, noticed);
					return;
				}
			}
			direct = navigation.clearOfFire(direct, prey);
			// It does not climb before it knows that it cannot reach in from below.
			if (places != null && isAtTheEndOf(direct)) {
				Vec3 above = Vec3.atBottomCenterOf(prey);
				if (mustClimbTo(quarry, noticed) && climb.begin(new Vec3(above.x, noticed.y, above.z))) {
					climbedFor = noticed;
					return;
				}
				if (climb.leavesNook()) {
					climbedFor = noticed;
					return;
				}
			}
			searchAgain(quarry, noticed);
		}
		navigation.moveTo(direct, 1);
	}

	private void searchAgain(ServerPlayer quarry, Vec3 noticed) {
		if (search == null) {
			search = new ScreecherStrikePlaces(screecher, quarry.getDimensions(quarry.getPose()).makeBoundingBox(noticed));
		}
	}

	/** The game takes one who is in the air to be on the ground below, however far down that is. */
	private boolean leadsTo(@Nullable Path path, Vec3 noticed) {
		return path != null && path.canReach() && path.getEndNode() != null
				&& noticed.y - path.getEndNode().y <= ScreecherPosture.STANDING.height() + screecher.movementSettings().reach();
	}

	/**
	 * The place in the block right above the one that they stand on. At an edge, that need not be the one below their
	 * middle. In a jump it is a little way down.
	 */
	private BlockPos whatHoldsUp(ServerPlayer quarry, Vec3 noticed) {
		ScreecherRoom room = screecher.room();
		AABB body = quarry.getDimensions(quarry.getPose()).makeBoundingBox(noticed);
		BlockPos middle = BlockPos.containing(noticed);
		for (int down = 0; down <= HIGHEST_JUMP; down++) {
			BlockPos level = middle.below(down);
			if (!room.shapeOf(level.below()).isEmpty()) {
				return level;
			}
			BlockPos nearest = null;
			double distance = Double.POSITIVE_INFINITY;
			for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(body.minX), level.getY(), Mth.floor(body.minZ),
					Mth.floor(body.maxX), level.getY(), Mth.floor(body.maxZ))) {
				double other = Vec3.atBottomCenterOf(pos).subtract(noticed).horizontalDistanceSqr();
				if (other < distance && !room.shapeOf(pos.below()).isEmpty()) {
					nearest = pos.immutable();
					distance = other;
				}
			}
			if (nearest != null) {
				return nearest;
			}
		}
		return middle;
	}

	private boolean isAtTheEndOf(@Nullable Path path) {
		return path != null && path.getEndNode() != null
				&& Vec3.atBottomCenterOf(path.getEndNode().asBlockPos()).closerThan(screecher.position(), AT_THE_END);
	}

	/** Not to one who is under a roof no higher than it can strike, or it would end up on top of every house. */
	private boolean mustClimbTo(ServerPlayer quarry, Vec3 noticed) {
		double highestStrike = screecher.getY() + ScreecherPosture.STANDING.height() + screecher.movementSettings().reach();
		return noticed.y > highestStrike || NightTracker.hasOpenSky((ServerLevel) screecher.level(),
				BlockPos.containing(noticed.add(0, quarry.getEyeHeight(), 0)));
	}
}
