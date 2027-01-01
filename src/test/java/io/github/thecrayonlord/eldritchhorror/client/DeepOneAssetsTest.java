package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.geckolib.loading.definition.animation.ActorAnimation;
import com.geckolib.loading.definition.geometry.GeometryDefinition;
import io.github.thecrayonlord.eldritchhorror.client.CreatureFiles.Change;
import io.github.thecrayonlord.eldritchhorror.entity.DeepOneVariant;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** Reads the Deep One's files with GeckoLib's own readers. */
class DeepOneAssetsTest {
	private static final String DEEP_ONE = "deep_one";
	private static final int TEXTURE_SIZE = 128;
	private static final double UNITS_PER_BLOCK = 16;
	private static final double TICK = 0.05;
	private static final double ROUNDING = 0.002;

	/** Its body without fins, arms and legs. */
	private static final Predicate<String> TRUNK = Set.of("body", "chest", "head", "jaw")::contains;
	/* How far each may stand out from its hitbox on any side, in blocks. */
	private static final double FINS_AND_LIMBS = 0.2;
	private static final double TRUNK_IN_ATTACK = 0.05;
	private static final double ARMS_IN_ATTACK = 0.75;
	/* It lies at full length in the water, and is longer than its hitbox is wide, as a swimming player is too. */
	private static final double TRUNK_IN_SWIM = 0.5;
	private static final double LIMBS_IN_SWIM = 0.95;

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
			BufferedImage texture = CreatureFiles.texture(DEEP_ONE + "_" + variant.name().toLowerCase(Locale.ROOT));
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
		assertWithin("at rest", Map.of(), 0, FINS_AND_LIMBS);
		for (String name : List.of("idle", "walk")) {
			throughout(name, (moment, pose) -> {
				assertWithin(moment, pose, 0, FINS_AND_LIMBS);
				assertAttackWithin(moment, pose, TRUNK_IN_ATTACK, ARMS_IN_ATTACK);
			});
		}
		throughout("swim", (moment, pose) -> {
			assertWithin(moment, pose, TRUNK_IN_SWIM, LIMBS_IN_SWIM);
			assertAttackWithin(moment, pose, TRUNK_IN_SWIM, LIMBS_IN_SWIM);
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

	private void assertAttackWithin(String moment, Map<String, Change> base, double trunk, double rest) {
		throughout("attack", (strike, pose) -> {
			Map<String, Change> both = new HashMap<>(base);
			both.putAll(pose);
			assertWithin(moment + " " + strike, both, trunk, rest);
		});
	}

	private void assertWithin(String moment, Map<String, Change> pose, double trunk, double rest) {
		assertWithin(moment + " its trunk", pose, TRUNK, trunk);
		assertWithin(moment + " a fin or limb", pose, TRUNK.negate(), rest);
	}

	private void assertWithin(String what, Map<String, Change> pose, Predicate<String> bones, double outside) {
		double reach = (width / 2 + outside + ROUNDING) * UNITS_PER_BLOCK;
		double top = (height + outside + ROUNDING) * UNITS_PER_BLOCK;
		for (Vector3d corner : CreatureFiles.corners(geometry, pose, bones)) {
			assertTrue(Math.abs(corner.x) <= reach && Math.abs(corner.z) <= reach && corner.y <= top
					&& corner.y >= -(outside + ROUNDING) * UNITS_PER_BLOCK, what + " reaches " + corner);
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
