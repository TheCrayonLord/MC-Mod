package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.geckolib.loading.definition.animation.ActorAnimation;
import com.geckolib.loading.definition.geometry.GeometryBone;
import com.geckolib.loading.definition.geometry.GeometryDefinition;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherColour;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherGait;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.ToDoubleFunction;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** Reads the screecher's files with GeckoLib's own readers, from where GeckoLib looks for them. */
class ScreecherAssetsTest {
	/** What {@code ModEntities} registers it as. */
	private static final String SCREECHER = "screecher";
	private static final double UNITS_PER_BLOCK = 16;
	private static final double TICKS_PER_SECOND = 20;
	/** How near to the ground a foot is that stands on it, in model units. One that is set down or lifted is soon farther off. */
	private static final double TOUCHING = 0.05;
	/** How much of its way a foot on the ground may slide along, at the most. */
	private static final double SLIDE = 0.25;
	/** How far ahead of its middle the wall is that it climbs, in model units: half its width, and a little. */
	private static final double WALL = 10.4;

	private final GeometryDefinition geometry = CreatureFiles.geometry(SCREECHER);
	private final Map<String, ActorAnimation> animations = CreatureFiles.animations(SCREECHER);

	@Test
	void hasTheBonesOfItsDesign() {
		Set<String> expected = Set.of("root", "hips", "leg_l_upper", "leg_r_upper", "leg_l_lower", "leg_r_lower", "foot_l",
				"foot_r", "torso", "ribs", "shoulders", "arm_l_upper", "arm_r_upper", "arm_l_lower", "arm_r_lower", "hand_l",
				"hand_r", "neck", "head", "jaw_l", "jaw_r");
		assertTrue(boneNames().containsAll(expected), () -> missing(expected, boneNames()));
	}

	@Test
	void everyParentIsABone() {
		CreatureFiles.assertEveryParentIsABone(geometry);
	}

	@Test
	void animationsOnlyMoveBonesThatExist() {
		animations.forEach((name, animation) -> assertTrue(boneNames().containsAll(animation.boneAnimations().keySet()),
				() -> name + ": " + missing(animation.boneAnimations().keySet(), boneNames())));
	}

	@Test
	void hasTheAnimationsThatTheEntityPlays() throws IOException {
		Set<String> loops = Arrays.stream(ScreecherGait.values()).map(ScreecherGait::animation).collect(Collectors.toSet());
		Set<String> actions = names(CreatureFiles.source("main", "entity/ScreecherEntity.java"), "_ANIMATION = \"(\\w+)\"");
		assertEquals(Set.of("idle", "walk", "run", "flee", "stoop", "crawl", "climb"), loops);
		assertEquals(Set.of("attack", "screech"), actions);
		assertEquals(Set.of("idle", "walk", "run", "flee", "stoop", "crawl", "climb", "attack", "screech"), animations.keySet());
		for (String name : loops) {
			assertTrue(animations.containsKey(name), name);
			assertTrue(animations.get(name).loop().left().orElse(false), name + " should loop");
		}
		for (String name : actions) {
			assertTrue(animations.containsKey(name), name);
			assertFalse(animations.get(name).loop().left().orElse(true), name + " should play once");
		}
	}

	/** Otherwise it would slide along on still legs while it strikes or screeches on the move. */
	@Test
	void actionsLeaveTheLegsToTheMovement() {
		for (String name : List.of("attack", "screech")) {
			for (String bone : animations.get(name).boneAnimations().keySet()) {
				assertFalse(bone.matches("root|hips|(leg|foot|toes)_.*"), name + " moves " + bone);
			}
		}
	}

	/** At half, one and two times the speed that it is made for, in blocks. */
	@Test
	void feetDoNotSlideOverTheGround() {
		for (ScreecherGait gait : List.of(ScreecherGait.WALK, ScreecherGait.STOOP, ScreecherGait.CRAWL)) {
			for (String foot : List.of("toes_l", "toes_r")) {
				for (double times : new double[] {0.5, 1, 2}) {
					assertFootStays(gait, foot, times * gait.speed(), corner -> corner.y, corner -> -corner.z);
				}
			}
		}
	}

	@Test
	void feetDoNotSlideOverTheWall() {
		for (String foot : List.of("toes_l", "toes_r")) {
			for (double times : new double[] {0.5, 1, 2}) {
				assertFootStays(ScreecherGait.CLIMB, foot, times * ScreecherGait.CLIMB.speed(),
						corner -> corner.z + WALL, corner -> corner.y);
			}
		}
	}

	/** While a foot touches, it goes back over the body as fast as the body goes ahead. */
	private void assertFootStays(ScreecherGait gait, String foot, double speed, ToDoubleFunction<Vector3d> off,
			ToDoubleFunction<Vector3d> ahead) {
		ActorAnimation animation = animations.get(gait.animation());
		double step = gait.rate(speed) / TICKS_PER_SECOND;
		int touching = 0;
		for (double time = 0; time < CreatureFiles.length(animation); time += 0.01) {
			List<Vector3d> before = CreatureFiles.corners(geometry, CreatureFiles.pose(animation, time), foot::equals);
			List<Vector3d> after = CreatureFiles.corners(geometry,
					CreatureFiles.pose(animation, (time + step) % CreatureFiles.length(animation)), foot::equals);
			if (lowest(before, off) > TOUCHING || lowest(after, off) > TOUCHING) {
				continue;
			}
			touching++;
			double back = (mean(before, ahead) - mean(after, ahead)) / UNITS_PER_BLOCK;
			double slid = Math.abs(speed / TICKS_PER_SECOND - back);
			assertTrue(slid <= SLIDE * speed / TICKS_PER_SECOND,
					gait + " at " + speed + ": " + foot + " slides " + slid + " at " + time);
		}
		assertTrue(touching > 10, gait + ": " + foot + " should touch the ground");
	}

	private static double lowest(List<Vector3d> corners, ToDoubleFunction<Vector3d> off) {
		return corners.stream().mapToDouble(off).min().orElseThrow();
	}

	private static double mean(List<Vector3d> corners, ToDoubleFunction<Vector3d> ahead) {
		return corners.stream().mapToDouble(ahead).average().orElseThrow();
	}

	@Test
	void fitsTheGapsThatItGoesThrough() {
		assertFits("stoop", 1.95);
		assertFits("crawl", 1.0);
	}

	private void assertFits(String name, double height) {
		ActorAnimation animation = animations.get(name);
		for (double time = 0; time <= CreatureFiles.length(animation); time += 0.01) {
			Map<String, CreatureFiles.Change> pose = CreatureFiles.pose(animation, time);
			for (GeometryBone bone : geometry.bones()) {
				for (Vector3d corner : CreatureFiles.corners(geometry, pose, bone.name()::equals)) {
					String where = name + " at " + time + ": " + bone.name() + " " + corner;
					assertTrue(corner.y <= height * UNITS_PER_BLOCK, where);
					assertTrue(bone.name().matches("(head|jaw|hand|fingers).*") || Math.abs(corner.x) <= 0.6 * UNITS_PER_BLOCK, where);
				}
			}
		}
	}

	@Test
	void everyColourPaintsEveryFace() throws IOException {
		for (ScreecherColour colour : ScreecherColour.values()) {
			BufferedImage texture = CreatureFiles.texture(colour.textureName());
			assertEquals(128, texture.getWidth());
			assertEquals(128, texture.getHeight());
			CreatureFiles.assertTextureIsOfTheStatedSize(geometry, texture);
			CreatureFiles.assertEveryFaceHasItsOwnPaintedPart(geometry, texture);
		}
	}

	/** Each land has one of its own. */
	@Test
	void coloursDiffer() throws IOException {
		Set<Integer> looks = new HashSet<>();
		for (ScreecherColour colour : ScreecherColour.values()) {
			BufferedImage texture = CreatureFiles.texture(colour.textureName());
			looks.add(Arrays.hashCode(texture.getRGB(0, 0, 128, 128, null, 0, 128)));
		}
		assertEquals(ScreecherColour.values().length, looks.size());
	}

	/** The entry point only runs inside a whole client, so this reads its source. */
	@Test
	void clientRegistersTheRenderer() throws IOException {
		String client = CreatureFiles.source("client", "client/EldritchHorrorClient.java");
		assertTrue(Pattern.compile("EntityRenderers\\.register\\([^;]*ModEntities\\.SCREECHER, ScreecherRenderer::new\\)")
				.matcher(client).find());
		assertTrue(client.contains("ModEntities.SCREECHER_PART, ScreecherPartRenderer::new"));
		assertTrue(Files.readString(Path.of("src/main/resources/fabric.mod.json"))
				.contains("io.github.thecrayonlord.eldritchhorror.client.EldritchHorrorClient"));
		assertTrue(CreatureFiles.source("main", "entity/ModEntities.java").contains("EldritchHorror.id(\"" + SCREECHER + "\")"));
	}

	private Set<String> boneNames() {
		return CreatureFiles.boneNames(geometry);
	}

	private static String missing(Set<String> wanted, Set<String> present) {
		Set<String> missing = new TreeSet<>(wanted);
		missing.removeAll(present);
		return "missing " + missing;
	}

	private static Set<String> names(String source, String pattern) {
		return Pattern.compile(pattern).matcher(source).results().map(match -> match.group(1)).collect(Collectors.toSet());
	}
}
