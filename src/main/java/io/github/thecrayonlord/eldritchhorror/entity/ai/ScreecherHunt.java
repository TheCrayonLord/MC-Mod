package io.github.thecrayonlord.eldritchhorror.entity.ai;

import io.github.thecrayonlord.eldritchhorror.core.ScreecherPosture;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import io.github.thecrayonlord.eldritchhorror.world.NightTracker;
import java.util.EnumSet;
import java.util.HashMap;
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

	private final ScreecherEntity screecher;
	private final ScreecherClimb climb;
	private int untilRepath;
	private int untilStrike;
	/** The exact place to stand to reach in, as following a path only brings it near. */
	private @Nullable Vec3 opening;
	/** How high its quarry was when it set out to climb to them. */
	private double climbedFor;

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
		if (climb.isUnderWay() && noticed.y < climbedFor - screecher.movementSettings().reach()) {
			// They are down from where they were.
			climb.stop();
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
			if (untilRepath <= 0) {
				untilRepath = REPATH_TICKS;
				approach(quarry, noticed);
			} else if (opening != null && screecher.getNavigation().isDone()) {
				screecher.getMoveControl().setWantedPosition(opening.x, opening.y, opening.z, 1);
			}
		}
	}

	private void approach(ServerPlayer quarry, Vec3 noticed) {
		opening = null;
		ScreecherNavigation navigation = screecher.getNavigation();
		BlockPos prey = BlockPos.containing(noticed);
		Path direct = navigation.planTo(prey);
		if (direct == null || !direct.canReach()) {
			Map<BlockPos, Vec3> places = placesToReachFrom(quarry, noticed);
			Path toOpening = navigation.planTo(places.keySet());
			if (toOpening != null && toOpening.canReach()) {
				opening = places.get(toOpening.getTarget());
				navigation.moveTo(toOpening, 1);
				return;
			}
			direct = navigation.clearOfFire(direct, prey);
			if (isAtTheEndOf(direct) && mustClimbTo(quarry, noticed) && climb.begin(noticed)) {
				climbedFor = noticed.y;
				return;
			}
		}
		navigation.moveTo(direct, 1);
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

	/** The places it would fit from which it could reach a quarry where it last noticed them, with that of its feet in each. */
	private Map<BlockPos, Vec3> placesToReachFrom(ServerPlayer quarry, Vec3 noticed) {
		Map<BlockPos, Vec3> places = new HashMap<>();
		AABB body = quarry.getDimensions(quarry.getPose()).makeBoundingBox(noticed);
		ScreecherRoom room = screecher.room();
		int reach = Mth.ceil(screecher.movementSettings().reach());
		BlockPos center = BlockPos.containing(noticed);
		for (BlockPos pos : BlockPos.betweenClosed(
				center.offset(-reach - 1, -reach - Mth.ceil(ScreecherPosture.STANDING.height()), -reach - 1),
				center.offset(reach + 1, reach + 1, reach + 1))) {
			if (!room.shapeOf(pos.below()).isEmpty()) {
				room.placeIn(pos).filter(place -> screecher.canReach(place.feet(), place.posture(), body))
						.ifPresent(place -> places.put(pos.immutable(), place.feet()));
			}
		}
		return places;
	}
}
