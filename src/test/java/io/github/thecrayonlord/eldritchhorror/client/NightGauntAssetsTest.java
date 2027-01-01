package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.geckolib.loading.definition.animation.ActorAnimation;
import com.geckolib.loading.definition.geometry.GeometryDefinition;
import io.github.thecrayonlord.eldritchhorror.client.CreatureFiles.Change;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** Reads the night-gaunt's files with GeckoLib's own readers. */
class NightGauntAssetsTest {
	private static final String NIGHT_GAUNT = "night_gaunt";
	private static final double UNITS_PER_BLOCK = 16;
	private static final double TICK = 0.05;
	private static final double ROUNDING = 0.001;
	/** How far it may reach past its hitbox on any side, in blocks, its wings aside. */
	private static final double REACH_OUTSIDE_HITBOX = 1.5;

	/* A player, in blocks. They are drawn a little smaller than their model of 32 units. */
	private static final double VEHICLE_ATTACHMENT = 0.6;
	private static final double EYES = 1.62;
	private static final double SHOULDERS = 24 / UNITS_PER_BLOCK * 0.9375;
	private static final double TOP = 2 * 0.9375;
	private static final double HALF_WIDTH = 0.5 * 0.9375;
	/* In model units: half as deep as their arms and body, and half as wide as their head and body. */
	private static final double HALF_DEPTH = 2 * 0.9375;
	private static final double HALF_HEAD = 4 * 0.9375;
	/** How far down their arms its hands may reach, and how far off them in front and behind, in model units. */
	private static final double GRIP_DEPTH = 6;
	private static final double GRIP_GAP = 1.6;
	private static final Predicate<String> HANDS = bone -> bone.matches("(left|right)_(hand|fingers|fingertips|thumb)");
	private static final Predicate<String> ARMS = bone -> bone.matches("(left|right)_(arm|forearm)");

	private final GeometryDefinition geometry = CreatureFiles.geometry(NIGHT_GAUNT);
	private final Map<String, ActorAnimation> animations = CreatureFiles.animations(NIGHT_GAUNT);

	@Test
	void hasTheBonesOfItsDesign() {
		assertTrue(CreatureFiles.boneNames(geometry).containsAll(Set.of("head", "body", "left_wing", "right_wing", "tail")));
		CreatureFiles.assertEveryParentIsABone(geometry);
	}

	@Test
	void everyFaceIsPainted() throws IOException {
		BufferedImage texture = CreatureFiles.texture(NIGHT_GAUNT);
		CreatureFiles.assertTextureIsOfTheStatedSize(geometry, texture);
		CreatureFiles.assertEveryFaceHasItsOwnPaintedPart(geometry, texture);
	}

	@Test
	void hasTheAnimationsThatTheEntityPlays() throws IOException {
		Set<String> played = Pattern.compile("thenLoop\\(\"(\\w+)\"\\)")
				.matcher(CreatureFiles.source("main", "entity/NightGauntEntity.java")).results()
				.map(match -> match.group(1)).collect(Collectors.toSet());
		assertEquals(Set.of("fly", "swoop", "carry"), played);
		assertEquals(played, animations.keySet());
		animations.forEach((name, animation) -> {
			assertTrue(animation.loop().left().orElse(false), name + " should loop");
			assertTrue(CreatureFiles.boneNames(geometry).containsAll(animation.boneAnimations().keySet()),
					name + " moves a bone that there is not");
		});
	}

	@Test
	void keepsNearItsHitbox() throws IOException {
		double reach = (size("sized\\(([\\d.]+)F") / 2 + REACH_OUTSIDE_HITBOX) * UNITS_PER_BLOCK + ROUNDING;
		assertWithin(reach, "at rest", Map.of());
		for (String name : animations.keySet()) {
			throughout(name, (moment, pose) -> assertWithin(reach, moment, pose));
		}
	}

	private void assertWithin(double reach, String moment, Map<String, Change> pose) {
		for (Vector3d corner : CreatureFiles.corners(geometry, pose, bone -> !bone.contains("wing"))) {
			assertTrue(Math.abs(corner.x) <= reach && Math.abs(corner.z) <= reach, moment + " it reaches " + corner);
		}
	}

	/** The game hangs the player at the attachment point that the entity states, whatever the model does. */
	@Test
	void carriesThePlayerInItsHandsAndClearOfItsBody() throws IOException {
		double feet = size("passengerAttachments\\((-?[\\d.]+)F") - VEHICLE_ATTACHMENT;
		double shoulders = (feet + SHOULDERS) * UNITS_PER_BLOCK;
		double top = (feet + TOP) * UNITS_PER_BLOCK;
		double eyes = (feet + EYES) * UNITS_PER_BLOCK;
		throughout("carry", (moment, pose) -> {
			for (String side : List.of("left", "right")) {
				String where = moment + " " + side + " hand";
				List<Vector3d> hand = CreatureFiles.corners(geometry, pose, HANDS.and(bone -> bone.startsWith(side)));
				double low = hand.stream().mapToDouble(Vector3d::y).min().orElseThrow();
				double high = hand.stream().mapToDouble(Vector3d::y).max().orElseThrow();
				assertTrue(high > shoulders && low > shoulders - GRIP_DEPTH, where + " hangs from " + high + " to " + low);
				double front = hand.stream().filter(corner -> corner.y < shoulders).mapToDouble(Vector3d::z).min().orElseThrow();
				double back = hand.stream().filter(corner -> corner.y < shoulders).mapToDouble(Vector3d::z).max().orElseThrow();
				assertTrue(front < -HALF_DEPTH && front > -HALF_DEPTH - GRIP_GAP, where + " is at " + front + " in front");
				assertTrue(back > HALF_DEPTH && back < HALF_DEPTH + GRIP_GAP, where + " is at " + back + " behind");
				double out = hand.stream().mapToDouble(corner -> Math.abs(corner.x)).average().orElseThrow();
				assertTrue(out > HALF_WIDTH / 2 * UNITS_PER_BLOCK && out < HALF_WIDTH * UNITS_PER_BLOCK,
						where + " is " + out + " to the side");
			}
			for (Vector3d point : pointsIn(CreatureFiles.corners(geometry, pose, HANDS.or(ARMS)))) {
				boolean inHead = Math.max(Math.abs(point.x), Math.abs(point.z)) < HALF_HEAD && point.y > shoulders && point.y < top;
				boolean inBody = Math.abs(point.x) < HALF_HEAD && Math.abs(point.z) < HALF_DEPTH && point.y < shoulders;
				assertTrue(!inHead && !inBody, moment + " an arm is in the player, at " + point);
			}
			for (Vector3d point : pointsIn(CreatureFiles.corners(geometry, pose, ARMS))) {
				assertTrue(point.y > shoulders || Math.abs(point.z) > HALF_DEPTH, moment + " an arm is in theirs, at " + point);
			}
			for (Vector3d corner : CreatureFiles.corners(geometry, pose, HANDS.or(ARMS).negate())) {
				boolean overThem = Math.abs(corner.x) < HALF_WIDTH * UNITS_PER_BLOCK && Math.abs(corner.z) < UNITS_PER_BLOCK / 2;
				assertTrue(!overThem || corner.y > top + UNITS_PER_BLOCK / 4, moment + " it is in the player, at " + corner);
			}
			for (Vector3d corner : CreatureFiles.corners(geometry, pose, bone -> true)) {
				assertTrue(corner.distance(0, eyes, 0) > UNITS_PER_BLOCK / 4, moment + " it is in their eyes, at " + corner);
			}
		});
	}

	/** The entry point only runs inside a whole client, so this reads its source. */
	@Test
	void clientRegistersTheRenderer() throws IOException {
		assertTrue(Pattern.compile("EntityRenderers\\.register\\([^;]*ModEntities\\.NIGHT_GAUNT, NightGauntRenderer::new\\)")
				.matcher(CreatureFiles.source("client", "client/EldritchHorrorClient.java")).find());
	}

	/** The corners of each cube, and points on the lines between them. */
	private static List<Vector3d> pointsIn(List<Vector3d> corners) {
		List<Vector3d> points = new ArrayList<>(corners);
		for (int cube = 0; cube < corners.size(); cube += 8) {
			for (int one = cube; one < cube + 8; one++) {
				for (int other = one + 1; other < cube + 8; other++) {
					for (double share = 0.1; share < 0.95; share += 0.1) {
						points.add(corners.get(one).lerp(corners.get(other), share, new Vector3d()));
					}
				}
			}
		}
		return points;
	}

	private interface Check {
		void at(String moment, Map<String, Change> pose);
	}

	private void throughout(String name, Check check) {
		ActorAnimation animation = animations.get(name);
		for (int tick = 0; tick * TICK <= animation.animLength() + ROUNDING; tick++) {
			check.at(name + " at tick " + tick + ":", CreatureFiles.pose(animation, tick * TICK));
		}
	}

	/** A number that the entity's type is given, from its source: registering it takes a running game. */
	private static double size(String pattern) throws IOException {
		String types = CreatureFiles.source("main", "entity/ModEntities.java");
		Matcher number = Pattern.compile(pattern).matcher(types.substring(types.indexOf("NightGauntEntity::new")));
		assertTrue(number.find(), pattern);
		return Double.parseDouble(number.group(1));
	}
}
