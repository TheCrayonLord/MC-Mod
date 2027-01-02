package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.loading.definition.animation.ActorAnimation;
import com.geckolib.loading.definition.animation.ActorAnimations;
import com.geckolib.loading.definition.animation.ActorBoneAnimationEntry;
import com.geckolib.loading.definition.geometry.Geometry;
import com.geckolib.loading.definition.geometry.GeometryBone;
import com.geckolib.loading.definition.geometry.GeometryCube;
import com.geckolib.loading.definition.geometry.GeometryDefinition;
import com.geckolib.loading.definition.geometry.GeometryUvMappingDetails;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.google.gson.Gson;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.jspecify.annotations.Nullable;

/** Reads a creature's files with GeckoLib's own readers, from where GeckoLib looks for them. */
final class CreatureFiles {
	private static final Path SOURCES = Path.of("src");
	private static final String PACKAGE = "java/io/github/thecrayonlord/eldritchhorror/";

	private CreatureFiles() {
	}

	static GeometryDefinition geometry(String name) {
		return read(Geometry.GSON, Geometry.class, "geckolib/models/", model(name).getModelResource(null), ".geo.json")
				.definitions()[0];
	}

	/** The shape of something that is no creature: {@code folder} is what the files of its kind are in. */
	static GeometryDefinition geometry(String name, String folder) {
		return read(Geometry.GSON, Geometry.class, "geckolib/models/",
				Identifier.fromNamespaceAndPath("eldritchhorror", folder + "/" + name), ".geo.json").definitions()[0];
	}

	static Map<String, ActorAnimation> animations(String name) {
		return read(ActorAnimations.GSON, ActorAnimations.class, "geckolib/animations/",
				model(name).getAnimationResource(null), ".animation.json").animations();
	}

	static BufferedImage texture(String name) throws IOException {
		try (InputStream file = open(model(name).getTextureResource(null), "", "")) {
			return ImageIO.read(file);
		}
	}

	static Set<String> boneNames(GeometryDefinition geometry) {
		return Arrays.stream(geometry.bones()).map(GeometryBone::name).collect(Collectors.toSet());
	}

	static GeometryCube[] cubes(GeometryBone bone) {
		return bone.cubes() == null ? new GeometryCube[0] : bone.cubes();
	}

	static void assertTextureIsOfTheStatedSize(GeometryDefinition geometry, BufferedImage texture) {
		assertEquals(texture.getWidth(), geometry.description().textureWidth());
		assertEquals(texture.getHeight(), geometry.description().textureHeight());
	}

	static void assertEveryParentIsABone(GeometryDefinition geometry) {
		for (GeometryBone bone : geometry.bones()) {
			assertTrue(bone.parent() == null || boneNames(geometry).contains(bone.parent()), bone.name());
		}
	}

	static void assertEveryFaceHasItsOwnPaintedPart(GeometryDefinition geometry, BufferedImage texture) {
		assertEveryFaceHasItsOwnPaintedPart(geometry, texture, cube -> false);
	}

	/**
	 * Of a torn cube, a face may be clear in places, but no more than half of it, unless it is an edge of one pixel. A
	 * torn cube may also lack a face.
	 */
	static void assertEveryFaceHasItsOwnPaintedPart(GeometryDefinition geometry, BufferedImage texture,
			Predicate<GeometryCube> torn) {
		String[][] owners = new String[texture.getHeight()][texture.getWidth()];
		for (GeometryBone bone : geometry.bones()) {
			for (int number = 0; number < cubes(bone).length; number++) {
				GeometryCube cube = cubes(bone)[number];
				for (Direction face : Direction.values()) {
					String owner = bone.name() + " cube " + number + " " + face;
					GeometryUvMappingDetails uv = cube.uv().uvFaceMapping().orElseThrow().fromDirection(face);
					if (uv == null && torn.test(cube)) {
						continue;
					}
					int left = (int) uv.uv().u();
					int top = (int) uv.uv().v();
					int right = left + (int) uv.uvSize().u();
					int bottom = top + (int) uv.uvSize().v();
					assertTrue(left >= 0 && top >= 0 && left < right && top < bottom
							&& right <= texture.getWidth() && bottom <= texture.getHeight(), owner + " is off the texture");
					int clear = 0;
					for (int y = top; y < bottom; y++) {
						for (int x = left; x < right; x++) {
							assertEquals(null, owners[y][x], owner + " overlaps another");
							int alpha = texture.getRGB(x, y) >>> 24;
							assertTrue(alpha == 0xFF || alpha == 0 && torn.test(cube), owner + " is not painted");
							clear += alpha == 0 ? 1 : 0;
							owners[y][x] = owner;
						}
					}
					assertTrue(right - left == 1 || 2 * clear <= (right - left) * (bottom - top), owner + " is mostly clear");
				}
			}
		}
	}

	/** How long an animation is, in seconds. */
	static double length(ActorAnimation animation) {
		return animation.animLength();
	}

	/** How far a bone is turned and moved from how it rests, as the files give it. */
	record Change(Vec3 turn, Vec3 move) {
		static final Change NONE = new Change(Vec3.ZERO, Vec3.ZERO);
	}

	/** What a moment of an animation does to each bone that it moves, in straight lines from key to key. */
	static Map<String, Change> pose(ActorAnimation animation, double seconds) {
		return animation.boneAnimations().entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey,
				bone -> new Change(at(bone.getValue().rotationKeyframes(), seconds),
						at(bone.getValue().positionKeyframes(), seconds))));
	}

	private static Vec3 at(@Nullable ActorBoneAnimationEntry keyframes, double seconds) {
		if (keyframes == null) {
			return Vec3.ZERO;
		}
		TreeMap<Double, Vec3> keys = new TreeMap<>();
		keyframes.keyframes().right().orElseThrow().forEach((time, key) -> keys.put(time, new Vec3(
				key.values().xValue().doubleValue(), key.values().yValue().doubleValue(), key.values().zValue().doubleValue())));
		Map.Entry<Double, Vec3> before = keys.floorEntry(seconds);
		Map.Entry<Double, Vec3> after = keys.ceilingEntry(seconds);
		if (before == null || after == null) {
			return (before == null ? after : before).getValue();
		}
		double between = after.getKey() - before.getKey();
		return between == 0 ? before.getValue()
				: before.getValue().lerp(after.getValue(), (seconds - before.getKey()) / between);
	}

	/* The files' X is turned around here, as GeckoLib does on loading them. */

	/** Where every corner of every cube of these bones is in a pose, in model units. */
	static List<Vector3d> corners(GeometryDefinition geometry, Map<String, Change> pose, Predicate<String> wanted) {
		Map<String, GeometryBone> bones = Arrays.stream(geometry.bones())
				.collect(Collectors.toMap(GeometryBone::name, Function.identity()));
		List<Vector3d> corners = new ArrayList<>();
		for (GeometryBone bone : geometry.bones()) {
			if (!wanted.test(bone.name())) {
				continue;
			}
			Matrix4d place = place(bone, bones, pose);
			for (GeometryCube cube : cubes(bone)) {
				Matrix4d cubePlace = new Matrix4d(place).mul(turned(cube.pivot(), cube.rotation()));
				for (int number = 0; number < 8; number++) {
					corners.add(cubePlace.transformPosition(corner(cube, number)));
				}
			}
		}
		return corners;
	}

	private static Matrix4d place(GeometryBone bone, Map<String, GeometryBone> bones, Map<String, Change> pose) {
		Matrix4d parent = bone.parent() == null ? new Matrix4d() : place(bones.get(bone.parent()), bones, pose);
		Vec3 atRest = bone.rotation() == null ? Vec3.ZERO : bone.rotation();
		Change change = pose.getOrDefault(bone.name(), Change.NONE);
		return parent.translate(-change.move().x, change.move().y, change.move().z)
				.mul(turned(bone.pivot(), atRest.add(change.turn())));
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

	/** The source of a class, for what only runs inside a whole client. */
	static String source(String sourceSet, String file) throws IOException {
		return Files.readString(SOURCES.resolve(sourceSet).resolve(PACKAGE + file));
	}

	private static DefaultedEntityGeoModel<GeoAnimatable> model(String name) {
		return new DefaultedEntityGeoModel<>(Identifier.fromNamespaceAndPath("eldritchhorror", name));
	}

	private static <T> T read(Gson gson, Class<T> type, String folder, Identifier id, String suffix) {
		try (Reader file = new InputStreamReader(open(id, folder, suffix), StandardCharsets.UTF_8)) {
			return gson.fromJson(file, type);
		} catch (IOException e) {
			throw new AssertionError(e);
		}
	}

	private static InputStream open(Identifier id, String folder, String suffix) {
		String path = "/assets/" + id.getNamespace() + "/" + folder + id.getPath() + suffix;
		InputStream file = CreatureFiles.class.getResourceAsStream(path);
		assertTrue(file != null, path + " does not exist");
		return file;
	}
}
