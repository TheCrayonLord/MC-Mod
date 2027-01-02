package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.geckolib.loading.definition.animation.ActorAnimation;
import com.geckolib.loading.definition.geometry.GeometryBone;
import com.geckolib.loading.definition.geometry.GeometryCube;
import com.geckolib.loading.definition.geometry.GeometryDefinition;
import com.geckolib.loading.definition.geometry.GeometryUvMappingDetails;
import io.github.thecrayonlord.eldritchhorror.client.CreatureFiles.Change;
import io.github.thecrayonlord.eldritchhorror.entity.DeepOneVariant;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.core.Direction;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** Reads the Deep One's files with GeckoLib's own readers. */
class DeepOneAssetsTest {
	private static final String DEEP_ONE = "deep_one";
	private static final int TEXTURE_SIZE = 128;
	private static final double UNITS_PER_BLOCK = 16;
	private static final double TICK = 0.05;
	private static final double ROUNDING = 0.002;

	private static final Predicate<String> TRUNK = Set.of("body", "chest")::contains;
	private static final Predicate<String> HEAD = Set.of("head", "jaw")::contains;
	private static final Predicate<String> ARMS = Pattern.compile("(left|right)_(arm|forearm|hand|fingers)").asMatchPredicate();
	private static final Predicate<String> FINS_AND_LEGS = TRUNK.or(HEAD).or(ARMS).negate();
	/* How far each part may stand out from its hitbox on any side, in blocks. */
	private static final Reach UPRIGHT = new Reach(0, 0.25, 0.2, 0.2);
	private static final Reach ATTACKING = new Reach(0.05, 0.3, 0.75, 0.2);
	/** It lies at full length in the water, and is longer than its hitbox is wide, as a swimming player is too. */
	private static final Reach SWIMMING = new Reach(0.35, 0.6, 0.4, 0.95);
	private static final Reach ATTACKING_IN_WATER = new Reach(0.35, 0.6, 0.9, 0.95);

	private record Reach(double trunk, double head, double arms, double finsAndLegs) {
	}

	private final GeometryDefinition geometry = CreatureFiles.geometry(DEEP_ONE);
	private final Map<String, ActorAnimation> animations = CreatureFiles.animations(DEEP_ONE);
	private final double width = size(1);
	private final double height = size(2);

	DeepOneAssetsTest() throws IOException {
	}

	@Test
	void hasTheBonesOfItsDesign() {
		assertTrue(CreatureFiles.boneNames(geometry).containsAll(Set.of("body", "chest", "head", "jaw", "head_fin", "chest_fin",
				"body_fin", "left_arm", "right_arm", "left_hand", "right_hand", "left_leg", "right_leg", "left_foot", "right_foot")));
		CreatureFiles.assertEveryParentIsABone(geometry);
	}

	/** One for each variant, each different from the others. */
	@Test
	void everyFaceIsPaintedInEveryVariant() throws IOException {
		Set<List<Integer>> looks = new HashSet<>();
		for (DeepOneVariant variant : DeepOneVariant.values()) {
			BufferedImage texture = CreatureFiles.texture(variant.textureName());
			assertArrayEquals(new int[] {TEXTURE_SIZE, TEXTURE_SIZE}, new int[] {texture.getWidth(), texture.getHeight()});
			CreatureFiles.assertTextureIsOfTheStatedSize(geometry, texture);
			CreatureFiles.assertEveryFaceHasItsOwnPaintedPart(geometry, texture);
			looks.add(Arrays.stream(texture.getRGB(0, 0, TEXTURE_SIZE, TEXTURE_SIZE, null, 0, TEXTURE_SIZE)).boxed()
					.toList());
		}
		assertEquals(3, looks.size());
	}

	@Test
	void hasTheAnimationsThatTheEntityPlays() throws IOException {
		String entity = CreatureFiles.source("main", "entity/DeepOneEntity.java");
		assertEquals(Set.of("idle", "walk", "swim"), named("thenLoop\\(\"(\\w+)\"\\)", entity));
		assertEquals(Set.of("attack"), named("ATTACK_ANIMATION = \"(\\w+)\"", entity));
		assertEquals(Set.of("idle", "walk", "swim", "attack"), animations.keySet());
		animations.forEach((name, animation) -> {
			assertEquals(!name.equals("attack"), animation.loop().left().orElse(false), name + " should loop, or not");
			assertTrue(CreatureFiles.boneNames(geometry).containsAll(animation.boneAnimations().keySet()),
					name + " moves a bone that there is not");
		});
	}

	private static Set<String> named(String pattern, String source) {
		return Pattern.compile(pattern).matcher(source).results().map(match -> match.group(1)).collect(Collectors.toSet());
	}

	/** An attack is played on top of the others, which go on moving what it leaves alone. */
	@Test
	void attacksWithoutStoppingItsLegs() {
		Set<String> moved = animations.get("attack").boneAnimations().keySet();
		assertFalse(moved.contains("body"));
		assertTrue(moved.stream().noneMatch(bone -> bone.matches(".*_(leg|shin|foot)")));
	}

	@Test
	void staysInItsHitbox() {
		assertWithin("at rest", Map.of(), UPRIGHT);
		for (String name : List.of("idle", "walk")) {
			throughout(name, (moment, pose) -> {
				assertWithin(moment, pose, UPRIGHT);
				assertAttackWithin(moment, pose, ATTACKING);
			});
		}
		throughout("swim", (moment, pose) -> {
			assertWithin(moment, pose, SWIMMING);
			assertAttackWithin(moment, pose, ATTACKING_IN_WATER);
		});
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

	private void assertAttackWithin(String moment, Map<String, Change> base, Reach reach) {
		throughout("attack", (strike, pose) -> {
			Map<String, Change> both = new HashMap<>(base);
			both.putAll(pose);
			assertWithin(moment + " " + strike, both, reach);
		});
	}

	private void assertWithin(String moment, Map<String, Change> pose, Reach reach) {
		assertWithin(moment + " its trunk", pose, TRUNK, reach.trunk());
		assertWithin(moment + " its head", pose, HEAD, reach.head());
		assertWithin(moment + " an arm", pose, ARMS, reach.arms());
		assertWithin(moment + " a fin or leg", pose, FINS_AND_LEGS, reach.finsAndLegs());
	}

	private void assertWithin(String what, Map<String, Change> pose, Predicate<String> bones, double outside) {
		double reach = (width / 2 + outside + ROUNDING) * UNITS_PER_BLOCK;
		double top = (height + outside + ROUNDING) * UNITS_PER_BLOCK;
		for (Vector3d corner : CreatureFiles.corners(geometry, pose, bones)) {
			assertTrue(Math.abs(corner.x) <= reach && Math.abs(corner.z) <= reach && corner.y <= top
					&& corner.y >= -(outside + ROUNDING) * UNITS_PER_BLOCK, what + " reaches " + corner);
		}
	}

	/** Or it would seem to float over its back, as it did while it swam. */
	@Test
	void theFinOnItsBackGrowsOutOfIt() {
		assertFinIsRooted("at rest", Map.of());
		throughout("swim", this::assertFinIsRooted);
	}

	private void assertFinIsRooted(String moment, Map<String, Change> pose) {
		List<Vector3d> trunk = CreatureFiles.corners(geometry, pose, TRUNK.or(HEAD));
		List<Vector3d> fin = CreatureFiles.corners(geometry, pose, Set.of("head_fin", "chest_fin", "body_fin")::contains);
		for (int cube = 0; cube < fin.size(); cube += 8) {
			// Each spine, and each piece of the skin between them, stands on the middle of its lower end.
			Vector3d root = new Vector3d(fin.get(cube)).add(fin.get(cube + 5)).mul(0.5);
			assertTrue(IntStream.range(0, trunk.size() / 8).anyMatch(part -> isInside(root, trunk.subList(part * 8, part * 8 + 8))),
					moment + " a part of its fin stands off its back at " + root);
		}
	}

	private static boolean isInside(Vector3d point, List<Vector3d> corners) {
		Vector3d off = new Vector3d(point).sub(corners.getFirst());
		return IntStream.of(1, 2, 4).allMatch(number -> {
			Vector3d edge = new Vector3d(corners.get(number)).sub(corners.getFirst());
			double along = off.dot(edge) / edge.lengthSquared();
			return along >= 0 && along <= 1;
		});
	}

	/** A pupil only four squares wide, black with its corners cut off, looks like a plus sign. Dark grey corners round it. */
	@Test
	void itsPupilsAreRound() throws IOException {
		for (DeepOneVariant variant : DeepOneVariant.values()) {
			BufferedImage texture = CreatureFiles.texture(variant.textureName());
			int dark = 0;
			int lessDark = 0;
			for (GeometryBone bone : geometry.bones()) {
				for (GeometryCube cube : bone.name().equals("head") ? CreatureFiles.cubes(bone) : new GeometryCube[0]) {
					// The eye's outermost piece, which alone is this thick.
					if (Math.abs(cube.size().x - 1.7) > ROUNDING) {
						continue;
					}
					GeometryUvMappingDetails outer = cube.uv().uvFaceMapping().orElseThrow().fromDirection(Direction.EAST);
					for (int x = 0; x < outer.uvSize().u(); x++) {
						for (int y = 0; y < outer.uvSize().v(); y++) {
							int green = texture.getRGB((int) outer.uv().u() + x, (int) outer.uv().v() + y) >> 8 & 255;
							dark += green < 30 ? 1 : 0;
							lessDark += green >= 30 && green < 120 ? 1 : 0;
						}
					}
				}
			}
			assertEquals(2 * 12, dark, variant + ": the black of its two pupils");
			assertEquals(2 * 4, lessDark, variant + ": their corners");
		}
	}

	/** The width or height of its hitbox, from the source of its type: registering it takes a running game. */
	private static double size(int which) throws IOException {
		String types = CreatureFiles.source("main", "entity/ModEntities.java");
		Matcher sized = Pattern.compile("sized\\(([\\d.]+)F, ([\\d.]+)F\\)")
				.matcher(types.substring(types.indexOf("DeepOneEntity::new")));
		assertTrue(sized.find());
		return Double.parseDouble(sized.group(which));
	}

	/** The entry point only runs inside a whole client, so this reads its source. */
	@Test
	void clientRegistersTheRenderer() throws IOException {
		assertTrue(Pattern.compile("EntityRenderers\\.register\\([^;]*ModEntities\\.DEEP_ONE, DeepOneRenderer::new\\)")
				.matcher(CreatureFiles.source("client", "client/EldritchHorrorClient.java")).find());
	}
}
