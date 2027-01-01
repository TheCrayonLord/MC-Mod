package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.geckolib.loading.definition.animation.ActorAnimation;
import com.geckolib.loading.definition.geometry.GeometryBone;
import com.geckolib.loading.definition.geometry.GeometryCube;
import com.geckolib.loading.definition.geometry.GeometryDefinition;
import io.github.thecrayonlord.eldritchhorror.core.StrangerForm;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Reads the files of the stranger's three forms with GeckoLib's own readers. */
class StrangerAssetsTest {
	private static final double UNITS_PER_BLOCK = 16;
	/** Half the width that the server takes it to have, and how much farther a hat brim or an elbow may be out. */
	private static final double HALF_WIDTH = 0.3 * UNITS_PER_BLOCK;
	private static final double OUTSIDE_WIDTH = 0.2 * UNITS_PER_BLOCK;
	/** The bones with the hat on them, and the elbows. */
	private static final Set<String> MAY_STAND_OUT = Set.of("head", "arm_l", "arm_r");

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
		GeometryDefinition geometry = geometry(form);
		Map<String, GeometryBone> bones = Arrays.stream(geometry.bones())
				.collect(Collectors.toMap(GeometryBone::name, Function.identity()));
		double top = 0;
		double bottom = height;
		for (GeometryBone bone : geometry.bones()) {
			double halfWidth = HALF_WIDTH + (MAY_STAND_OUT.contains(bone.name()) ? OUTSIDE_WIDTH : 0);
			for (GeometryCube cube : CreatureFiles.cubes(bone)) {
				for (int corner = 0; corner < 8; corner++) {
					Vector3d point = place(bone, bones).mul(turned(cube.pivot(), cube.rotation()))
							.transformPosition(corner(cube, corner));
					top = Math.max(top, point.y);
					bottom = Math.min(bottom, point.y);
					assertTrue(Math.abs(point.x) <= halfWidth, bone.name() + " is " + point.x + " to the side");
				}
			}
		}
		assertTrue(top <= height, "it is " + top + " tall, of " + height);
		assertTrue(top >= height - 0.1 * UNITS_PER_BLOCK, "it is only " + top + " tall, of " + height);
		assertEquals(0, bottom, 0.1, "its feet should be on the ground");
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

	/* The files' X is turned around here, as GeckoLib does on loading them. */

	private static Matrix4d place(GeometryBone bone, Map<String, GeometryBone> bones) {
		Matrix4d parent = bone.parent() == null ? new Matrix4d() : place(bones.get(bone.parent()), bones);
		return parent.mul(turned(bone.pivot(), bone.rotation()));
	}

	private static Matrix4d turned(Vec3 pivot, Vec3 rotation) {
		if (rotation == null) {
			return new Matrix4d();
		}
		return new Matrix4d().translate(-pivot.x, pivot.y, pivot.z)
				.rotateZ(Math.toRadians(rotation.z)).rotateY(Math.toRadians(-rotation.y)).rotateX(Math.toRadians(-rotation.x))
				.translate(pivot.x, -pivot.y, -pivot.z);
	}

	private static Vector3d corner(GeometryCube cube, int number) {
		return new Vector3d(-(cube.origin().x + (number & 1) * cube.size().x),
				cube.origin().y + (number >> 1 & 1) * cube.size().y, cube.origin().z + (number >> 2) * cube.size().z);
	}
}
