package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.loading.definition.animation.ActorAnimation;
import com.geckolib.loading.definition.animation.ActorAnimations;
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
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;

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
		String[][] owners = new String[texture.getHeight()][texture.getWidth()];
		for (GeometryBone bone : geometry.bones()) {
			for (int number = 0; number < cubes(bone).length; number++) {
				for (Direction face : Direction.values()) {
					String owner = bone.name() + " cube " + number + " " + face;
					GeometryUvMappingDetails uv = cubes(bone)[number].uv().uvFaceMapping().orElseThrow().fromDirection(face);
					int left = (int) uv.uv().u();
					int top = (int) uv.uv().v();
					int right = left + (int) uv.uvSize().u();
					int bottom = top + (int) uv.uvSize().v();
					assertTrue(left >= 0 && top >= 0 && left < right && top < bottom
							&& right <= texture.getWidth() && bottom <= texture.getHeight(), owner + " is off the texture");
					for (int y = top; y < bottom; y++) {
						for (int x = left; x < right; x++) {
							assertEquals(null, owners[y][x], owner + " overlaps another");
							assertEquals(0xFF, texture.getRGB(x, y) >>> 24, owner + " is not painted");
							owners[y][x] = owner;
						}
					}
				}
			}
		}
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
