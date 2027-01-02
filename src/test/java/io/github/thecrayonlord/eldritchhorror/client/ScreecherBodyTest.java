package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.geckolib.loading.definition.animation.ActorAnimation;
import com.geckolib.loading.definition.geometry.GeometryDefinition;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherBody;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherGait;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherPosture;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** Holds the boxes at which the screecher's head and claws are hit against its model, as that is what players see. */
class ScreecherBodyTest {
	private static final double[] YAWS = {0, 90, 215};
	private static final double NEAR = 0.35;
	private static final double UNITS_PER_BLOCK = 16;
	private static final double TICK = 0.05;
	private static final Vector3d FEET = new Vector3d(10, 64, -3);

	private final GeometryDefinition geometry = CreatureFiles.geometry("screecher");
	private final Map<String, ActorAnimation> animations = CreatureFiles.animations("screecher");

	@Test
	void partsAreWhereTheModelHasThemInEachPosture() {
		for (ScreecherPosture posture : ScreecherPosture.values()) {
			ScreecherGait resting = ScreecherGait.of(posture, false, false, 0);
			for (double yaw : YAWS) {
				assertPartsFit(ScreecherBody.parts(posture, FEET.x, FEET.y, FEET.z, yaw, yaw), resting, yaw, posture + " at " + yaw);
			}
		}
	}

	@Test
	void partsAreWhereTheModelHasThemOnAWall() {
		for (double yaw : YAWS) {
			assertPartsFit(ScreecherBody.parts(ScreecherGait.CLIMB, FEET.x, FEET.y, FEET.z, yaw, yaw), ScreecherGait.CLIMB, yaw,
					"climbing at " + yaw);
		}
	}

	private void assertPartsFit(List<ScreecherBody.Box> parts, ScreecherGait gait, double yaw, String where) {
		Map<String, CreatureFiles.Change> pose = CreatureFiles.pose(animations.get(gait.animation()), 0);
		assertEquals(ScreecherBody.PARTS, parts.size());
		assertNear(parts.get(ScreecherBody.HEAD), inWorld(middle(pose, "head"::equals), yaw), "head, " + where);
		assertNear(parts.get(ScreecherBody.LEFT_CLAW), inWorld(middle(pose, "hand_l"::equals), yaw), "left, " + where);
		assertNear(parts.get(ScreecherBody.RIGHT_CLAW), inWorld(middle(pose, "hand_r"::equals), yaw), "right, " + where);
	}

	private static void assertNear(ScreecherBody.Box box, Vector3d middle, String where) {
		assertTrue(box.holds(middle.x, middle.y, middle.z), () -> where + ": " + box + " should hold " + middle);
		double off = middle.distance(box.x(), box.y() + box.height() / 2, box.z());
		assertTrue(off <= NEAR, () -> where + ": " + box + " is " + off + " blocks from " + middle);
	}

	/** On the move its claws swing to and fro, but its head stays about where it is. */
	@Test
	void headIsHitWhereItIsSeenOnTheMove() {
		for (ScreecherGait gait : ScreecherGait.values()) {
			ScreecherBody.Box head = ScreecherBody.parts(gait, FEET.x, FEET.y, FEET.z, 0, 0).get(ScreecherBody.HEAD);
			ActorAnimation animation = animations.get(gait.animation());
			for (double time = 0; time < CreatureFiles.length(animation); time += TICK) {
				Vector3d middle = inWorld(middle(CreatureFiles.pose(animation, time), "head"::equals), 0);
				assertTrue(head.holds(middle.x, middle.y, middle.z), gait + ": " + head + " should hold " + middle);
			}
		}
	}

	/** Along X to the east and Z to the south, a head that turns right from south goes west. */
	@Test
	void headBoxGoesWithTheTurnOfTheHead() {
		ScreecherBody.Box ahead = ScreecherBody.parts(ScreecherPosture.STANDING, 0, 0, 0, 0, 0).get(ScreecherBody.HEAD);
		ScreecherBody.Box right = ScreecherBody.parts(ScreecherPosture.STANDING, 0, 0, 0, 0, 60).get(ScreecherBody.HEAD);
		assertEquals(0, ahead.x(), 1e-6);
		assertTrue(right.x() < -0.2 && right.z() < ahead.z(), right.toString());
		assertEquals(ahead.y(), right.y(), 1e-6);
		assertEquals(ScreecherBody.parts(ScreecherPosture.STANDING, 0, 0, 0, 10, 10 + ScreecherBody.MAX_HEAD_YAW),
				ScreecherBody.parts(ScreecherPosture.STANDING, 0, 0, 0, 10, 170), "as far as it turns");
		ScreecherBody.Box across = ScreecherBody.parts(ScreecherPosture.STANDING, 0, 0, 0, 350, 20).get(ScreecherBody.HEAD);
		ScreecherBody.Box same = ScreecherBody.parts(ScreecherPosture.STANDING, 0, 0, 0, -10, 20).get(ScreecherBody.HEAD);
		assertEquals(same.x(), across.x(), 1e-6);
	}

	@Test
	void sharesOfTheTurnOfTheHeadAddUp() {
		assertEquals(1, ScreecherBody.NECK_SHARE + ScreecherBody.NECK_UPPER_SHARE + ScreecherBody.HEAD_SHARE, 1e-9);
	}

	private Vector3d middle(Map<String, CreatureFiles.Change> pose, Predicate<String> bones) {
		List<Vector3d> corners = CreatureFiles.corners(geometry, pose, bones);
		Vector3d low = new Vector3d(Double.POSITIVE_INFINITY);
		Vector3d high = new Vector3d(Double.NEGATIVE_INFINITY);
		corners.forEach(corner -> {
			low.min(corner);
			high.max(corner);
		});
		return low.add(high).div(2 * UNITS_PER_BLOCK);
	}

	/** The model faces north with its right to the east. A creature with a yaw of 0 faces south. */
	private static Vector3d inWorld(Vector3d model, double yaw) {
		return new Vector3d(model).rotateY(Math.toRadians(180 - yaw)).add(FEET);
	}
}
