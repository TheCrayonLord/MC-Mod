package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.geckolib.loading.definition.animation.ActorAnimation;
import com.geckolib.loading.definition.geometry.GeometryDefinition;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherColour;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Reads the screecher's files with GeckoLib's own readers, from where GeckoLib looks for them. */
class ScreecherAssetsTest {
	/** What {@code ModEntities} registers it as. */
	private static final String SCREECHER = "screecher";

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
		String entity = CreatureFiles.source("main", "entity/ScreecherEntity.java");
		Set<String> loops = names(entity, "thenLoop\\(\"(\\w+)\"\\)");
		Set<String> actions = names(entity, "_ANIMATION = \"(\\w+)\"");
		assertEquals(Set.of("idle", "walk", "run", "flee"), loops);
		assertEquals(Set.of("attack", "screech"), actions);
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

	@Test
	void textureIsOfTheSizeThatTheModelStates() throws IOException {
		BufferedImage texture = CreatureFiles.texture(SCREECHER);
		assertEquals(128, texture.getWidth());
		assertEquals(128, texture.getHeight());
		CreatureFiles.assertTextureIsOfTheStatedSize(geometry, texture);
	}

	@Test
	void everyFaceHasItsOwnPaintedPartOfTheTexture() throws IOException {
		CreatureFiles.assertEveryFaceHasItsOwnPaintedPart(geometry, CreatureFiles.texture(SCREECHER));
	}

	@Test
	void everyColourHasItsTexture() throws IOException {
		for (ScreecherColour colour : ScreecherColour.values()) {
			CreatureFiles.assertTextureIsOfTheStatedSize(geometry, CreatureFiles.texture(colour.textureName()));
		}
	}

	/** The entry point only runs inside a whole client, so this reads its source. */
	@Test
	void clientRegistersTheRenderer() throws IOException {
		String client = CreatureFiles.source("client", "client/EldritchHorrorClient.java");
		assertTrue(Pattern.compile("EntityRenderers\\.register\\([^;]*ModEntities\\.SCREECHER, ScreecherRenderer::new\\)")
				.matcher(client).find());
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
