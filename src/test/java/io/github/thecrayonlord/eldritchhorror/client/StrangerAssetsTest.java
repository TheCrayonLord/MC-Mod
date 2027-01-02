package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.geckolib.loading.definition.animation.ActorAnimation;
import com.geckolib.loading.definition.geometry.GeometryBone;
import com.geckolib.loading.definition.geometry.GeometryCube;
import com.geckolib.loading.definition.geometry.GeometryDefinition;
import com.geckolib.loading.definition.geometry.GeometryUvMappingDetails;
import io.github.thecrayonlord.eldritchhorror.core.StrangerForm;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.core.Direction;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Reads the files of the stranger's five forms with GeckoLib's own readers. */
class StrangerAssetsTest {
	private static final double UNITS_PER_BLOCK = 16;
	private static final double TICK = 0.05;
	private static final double CLOTH_THICKNESS = 0.2;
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
		CreatureFiles.assertEveryFaceHasItsOwnPaintedPart(geometry(form), texture,
				cube -> form == StrangerForm.MOURNER && isCloth(cube));
	}

	/** Only the Mourner's cloth hangs in sheets this thin, with torn edges. */
	private static boolean isCloth(GeometryCube cube) {
		return Math.min(cube.size().x(), Math.min(cube.size().y(), cube.size().z())) <= CLOTH_THICKNESS + ROUNDING;
	}

	/** The game draws a pixel of it or leaves it out, and would draw a half clear one as if it were whole. */
	@ParameterizedTest
	@EnumSource
	void noPixelIsHalfClear(StrangerForm form) throws IOException {
		BufferedImage texture = CreatureFiles.texture(fileName(form));
		for (int y = 0; y < texture.getHeight(); y++) {
			for (int x = 0; x < texture.getWidth(); x++) {
				int alpha = texture.getRGB(x, y) >>> 24;
				assertTrue(alpha == 0 || alpha == 0xFF, "alpha " + alpha + " at " + x + ", " + y);
			}
		}
	}

	@Test
	void theMournersClothIsTorn() throws IOException {
		GeometryDefinition geometry = geometry(StrangerForm.MOURNER);
		BufferedImage texture = CreatureFiles.texture(fileName(StrangerForm.MOURNER));
		List<GeometryCube> sheets = Arrays.stream(geometry.bones()).flatMap(bone -> Arrays.stream(CreatureFiles.cubes(bone)))
				.filter(StrangerAssetsTest::isCloth).toList();
		assertEquals(10, sheets.size());
		for (GeometryCube sheet : sheets) {
			assertTrue(Arrays.stream(Direction.values()).map(sheet.uv().uvFaceMapping().orElseThrow()::fromDirection)
					.filter(Objects::nonNull).anyMatch(uv -> hasClearPixel(texture, uv)), sheet + " is whole");
		}
	}

	/** What is torn off the cloth all round is gone: nothing is left of it in the air. */
	@Test
	void noScrapHangsBesideTheCloth() throws IOException {
		BufferedImage texture = CreatureFiles.texture(fileName(StrangerForm.MOURNER));
		for (GeometryBone bone : geometry(StrangerForm.MOURNER).bones()) {
			for (GeometryCube sheet : CreatureFiles.cubes(bone)) {
				if (isCloth(sheet)) {
					for (Direction side : Direction.Plane.HORIZONTAL) {
						assertEquals(0, looseParts(texture, sheet.uv().uvFaceMapping().orElseThrow().fromDirection(side)),
								"loose pixels on the " + side + " of " + sheet);
					}
				}
			}
		}
	}

	/** How many painted pixels of a face do not hang together with its upper edge. */
	private static int looseParts(BufferedImage texture, GeometryUvMappingDetails uv) {
		int width = (int) uv.uvSize().u();
		int height = (int) uv.uvSize().v();
		boolean[][] loose = new boolean[height][width];
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				loose[y][x] = texture.getRGB((int) uv.uv().u() + x, (int) uv.uv().v() + y) >>> 24 != 0;
			}
		}
		for (int x = 0; x < width; x++) {
			follow(loose, x, 0);
		}
		return (int) Arrays.stream(loose).flatMapToInt(row -> IntStream.range(0, width).filter(x -> row[x])).count();
	}

	private static void follow(boolean[][] loose, int x, int y) {
		if (y >= 0 && y < loose.length && x >= 0 && x < loose[y].length && loose[y][x]) {
			loose[y][x] = false;
			follow(loose, x + 1, y);
			follow(loose, x - 1, y);
			follow(loose, x, y + 1);
			follow(loose, x, y - 1);
		}
	}

	private static boolean hasClearPixel(BufferedImage texture, GeometryUvMappingDetails uv) {
		return IntStream.range(0, (int) uv.uvSize().v()).anyMatch(y -> IntStream.range(0, (int) uv.uvSize().u())
				.anyMatch(x -> texture.getRGB((int) uv.uv().u() + x, (int) uv.uv().v() + y) >>> 24 == 0));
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
