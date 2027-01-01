package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.geckolib.loading.definition.animation.ActorAnimation;
import com.geckolib.loading.definition.animation.ActorAnimations;
import com.geckolib.loading.definition.geometry.Geometry;
import com.geckolib.loading.definition.geometry.GeometryBone;
import com.geckolib.loading.definition.geometry.GeometryCube;
import com.geckolib.loading.definition.geometry.GeometryDefinition;
import com.geckolib.loading.definition.geometry.GeometryUvMappingDetails;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.google.gson.Gson;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

/** Reads the screecher's files with GeckoLib's own readers, from where GeckoLib looks for them. */
class ScreecherAssetsTest {
	private static final Path SOURCES = Path.of("src");
	private static final String PACKAGE = "java/io/github/thecrayonlord/eldritchhorror/";
	/** What {@code ModEntities} registers it as. */
	private static final Identifier SCREECHER = Identifier.fromNamespaceAndPath("eldritchhorror", "screecher");
	private static final DefaultedEntityGeoModel<ScreecherEntity> MODEL = new DefaultedEntityGeoModel<>(SCREECHER);

	private final GeometryDefinition geometry = read(Geometry.GSON, Geometry.class,
			"geckolib/models/", MODEL.getModelResource(null), ".geo.json").definitions()[0];
	private final Map<String, ActorAnimation> animations = read(ActorAnimations.GSON, ActorAnimations.class,
			"geckolib/animations/", MODEL.getAnimationResource(null), ".animation.json").animations();

	@Test
	void hasTheBonesOfItsDesign() {
		Set<String> expected = Set.of("root", "hips", "leg_l_upper", "leg_r_upper", "leg_l_lower", "leg_r_lower", "foot_l",
				"foot_r", "torso", "ribs", "shoulders", "arm_l_upper", "arm_r_upper", "arm_l_lower", "arm_r_lower", "hand_l",
				"hand_r", "neck", "head", "jaw_l", "jaw_r");
		assertTrue(boneNames().containsAll(expected), () -> missing(expected, boneNames()));
	}

	@Test
	void everyParentIsABone() {
		for (GeometryBone bone : geometry.bones()) {
			assertTrue(bone.parent() == null || boneNames().contains(bone.parent()), bone.name());
		}
	}

	@Test
	void animationsOnlyMoveBonesThatExist() {
		animations.forEach((name, animation) -> assertTrue(boneNames().containsAll(animation.boneAnimations().keySet()),
				() -> name + ": " + missing(animation.boneAnimations().keySet(), boneNames())));
	}

	@Test
	void hasTheAnimationsThatTheEntityPlays() throws IOException {
		String entity = source("main", "entity/ScreecherEntity.java");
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
		BufferedImage texture = texture();
		assertEquals(128, texture.getWidth());
		assertEquals(128, texture.getHeight());
		assertEquals(texture.getWidth(), geometry.description().textureWidth());
		assertEquals(texture.getHeight(), geometry.description().textureHeight());
	}

	@Test
	void everyFaceHasItsOwnPaintedPartOfTheTexture() throws IOException {
		BufferedImage texture = texture();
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

	/** The entry point only runs inside a whole client, so this reads its source. */
	@Test
	void clientRegistersTheRenderer() throws IOException {
		String client = source("client", "client/EldritchHorrorClient.java");
		assertTrue(Pattern.compile("EntityRenderers\\.register\\([^;]*ModEntities\\.SCREECHER, ScreecherRenderer::new\\)")
				.matcher(client).find());
		assertTrue(Files.readString(SOURCES.resolve("main/resources/fabric.mod.json"))
				.contains("io.github.thecrayonlord.eldritchhorror.client.EldritchHorrorClient"));
		assertTrue(source("main", "entity/ModEntities.java").contains("EldritchHorror.id(\"" + SCREECHER.getPath() + "\")"));
	}

	private Set<String> boneNames() {
		return Arrays.stream(geometry.bones()).map(GeometryBone::name).collect(Collectors.toSet());
	}

	private static GeometryCube[] cubes(GeometryBone bone) {
		return bone.cubes() == null ? new GeometryCube[0] : bone.cubes();
	}

	private static String missing(Set<String> wanted, Set<String> present) {
		Set<String> missing = new TreeSet<>(wanted);
		missing.removeAll(present);
		return "missing " + missing;
	}

	private static Set<String> names(String source, String pattern) {
		return Pattern.compile(pattern).matcher(source).results().map(match -> match.group(1)).collect(Collectors.toSet());
	}

	private static String source(String sourceSet, String file) throws IOException {
		return Files.readString(SOURCES.resolve(sourceSet).resolve(PACKAGE + file));
	}

	private static BufferedImage texture() throws IOException {
		try (InputStream file = open(MODEL.getTextureResource(null), "", "")) {
			return ImageIO.read(file);
		}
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
		InputStream file = ScreecherAssetsTest.class.getResourceAsStream(path);
		assertTrue(file != null, path + " does not exist");
		return file;
	}
}
