package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.geckolib.loading.definition.animation.ActorAnimation;
import com.geckolib.loading.definition.geometry.GeometryDefinition;
import io.github.thecrayonlord.eldritchhorror.core.StrangerForm;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Reads the files of the stranger's three forms with GeckoLib's own readers. */
class StrangerAssetsTest {
	private static final double UNITS_PER_BLOCK = 16;
	private static final double TICK = 0.05;
	/** What the files' rounding may add. */
	private static final double ROUNDING = 0.001;

	private final Map<String, ActorAnimation> animations = CreatureFiles.animations("stranger");

	@ParameterizedTest
	@EnumSource
	void hasAHeadAndABody(StrangerForm form) {
		GeometryDefinition geometry = geometry(form);
		assertTrue(CreatureFiles.boneNames(geometry).containsAll(Set.of("head", "body")));
		CreatureFiles.assertEveryParentIsABone(geometry);
	}

	@ParameterizedTest
	@EnumSource
	void everyFaceIsPainted(StrangerForm form) throws IOException {
		BufferedImage texture = CreatureFiles.texture(fileName(form));
		CreatureFiles.assertTextureIsOfTheStatedSize(geometry(form), texture);
		CreatureFiles.assertEveryFaceHasItsOwnPaintedPart(geometry(form), texture);
	}

	/** The server looks for cover and lines of sight for a figure of this height and width. */
	@ParameterizedTest
	@EnumSource
	void fitsTheSizeThatTheServerHides(StrangerForm form) {
		double height = form.height() * UNITS_PER_BLOCK;
		List<Vector3d> corners = CreatureFiles.corners(geometry(form), Map.of(), bone -> true);
		double top = highest(corners);
		double bottom = corners.stream().mapToDouble(Vector3d::y).min().orElseThrow();
		double widest = corners.stream().mapToDouble(corner -> Math.abs(corner.x)).max().orElseThrow();
		assertTrue(widest <= form.halfWidth() * UNITS_PER_BLOCK + ROUNDING, "it reaches " + widest + " to the side");
		assertTrue(top >= height - 0.1 * UNITS_PER_BLOCK, "it is only " + top + " tall, of " + height);
		assertEquals(0, bottom, 0.1, "its feet should be on the ground");
	}

	@ParameterizedTest
	@EnumSource
	void neverStandsTallerThanItsCover(StrangerForm form) {
		double height = form.height() * UNITS_PER_BLOCK;
		GeometryDefinition geometry = geometry(form);
		animations.forEach((name, animation) -> {
			for (int tick = 0; tick * TICK <= animation.animLength() + ROUNDING; tick++) {
				double top = highest(CreatureFiles.corners(geometry, CreatureFiles.pose(animation, tick * TICK),
						bone -> true));
				assertTrue(top <= height, name + " makes it " + top + " tall, of " + height + ", at tick " + tick);
			}
		});
	}

	/** A turn of the root around Z, as the file has it, leans the stranger to its own left if it is above 0. */
	@Test
	void slipsLeanToTheirOwnSide() {
		assertTrue(rootLeanAtTheEndOf("slip") > 0, "slip should lean to its left");
		assertTrue(rootLeanAtTheEndOf("slip_right") < 0, "slip_right should lean to its right");
	}

	@Test
	void animationsOnlyMoveBonesThatEveryFormHas() {
		for (StrangerForm form : StrangerForm.values()) {
			animations.forEach((name, animation) -> assertTrue(
					CreatureFiles.boneNames(geometry(form)).containsAll(animation.boneAnimations().keySet()), form + " " + name));
		}
	}

	@Test
	void hasTheAnimationsThatTheEntityPlays() throws IOException {
		Set<String> played = Pattern.compile("then(?:Loop|PlayAndHold)\\(\"(\\w+)\"\\)")
				.matcher(CreatureFiles.source("main", "entity/StrangerEntity.java")).results()
				.map(match -> match.group(1)).collect(Collectors.toSet());
		assertEquals(Set.of("idle", "slip", "slip_right"), played);
		assertEquals(played, animations.keySet());
		assertTrue(animations.get("idle").loop().left().orElse(false), "idle should loop");
		assertFalse(animations.get("slip").loop().left().orElse(true), "slip should play once");
		assertFalse(animations.get("slip_right").loop().left().orElse(true), "slip_right should play once");
	}

	/** The entry point only runs inside a whole client, so this reads its source. */
	@Test
	void clientRegistersTheRendererAndTheManager() throws IOException {
		String client = CreatureFiles.source("client", "client/EldritchHorrorClient.java");
		assertTrue(Pattern.compile("EntityRenderers\\.register\\([^;]*ModEntities\\.STRANGER, StrangerRenderer::new\\)")
				.matcher(client).find());
		assertTrue(client.contains("StrangerManager.register()"));
	}

	private static GeometryDefinition geometry(StrangerForm form) {
		return CreatureFiles.geometry(fileName(form));
	}

	private static String fileName(StrangerForm form) {
		return "stranger_" + form.name().toLowerCase(Locale.ROOT);
	}

	private double rootLeanAtTheEndOf(String name) {
		ActorAnimation animation = animations.get(name);
		return CreatureFiles.pose(animation, animation.animLength()).get("root").turn().z;
	}

	private static double highest(List<Vector3d> corners) {
		return corners.stream().mapToDouble(Vector3d::y).max().orElseThrow();
	}
}
