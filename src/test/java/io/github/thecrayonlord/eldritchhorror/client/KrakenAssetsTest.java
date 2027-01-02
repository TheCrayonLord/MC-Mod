package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.geckolib.loading.definition.animation.ActorAnimation;
import com.geckolib.loading.definition.geometry.GeometryBone;
import com.geckolib.loading.definition.geometry.GeometryCube;
import com.geckolib.loading.definition.geometry.GeometryDefinition;
import com.geckolib.loading.definition.geometry.GeometryUvMapping;
import com.geckolib.loading.definition.geometry.GeometryUvMappingDetails;
import com.google.gson.JsonParser;
import io.github.thecrayonlord.eldritchhorror.client.CreatureFiles.Change;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenBody;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenShadowEntity;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** Reads the kraken's files with GeckoLib's own readers. */
class KrakenAssetsTest {
	private static final String TENTACLE = "kraken_tentacle";
	private static final String SHADOW = "kraken_shadow";
	private static final String SHADOW_BODY = "kraken_shadow_body";
	private static final HorrorConfig DEFAULTS = HorrorConfig.defaults();
	private static final double UNITS_PER_BLOCK = 16;
	private static final double TICK = 0.05;
	private static final Predicate<String> ALL = bone -> true;
	private static final Map<String, List<String>> ITS_RECORDINGS = Map.of(
			"kraken_rumble", List.of("kraken_rumble"),
			"kraken_rise", List.of("kraken_rise"),
			"kraken_hurt", numbered("kraken_hurt", 7),
			"kraken_crush", numbered("kraken_crush", 5));

	/* How far what is above the water may stand out from its hitbox, in blocks: to the sides and back, towards the
	 * boat, and above. It can be struck from up to 1 block outside that box (its pick radius). */
	private static final Map<String, Reach> REACHES = Map.of(
			"rise", new Reach(0.45, 2.3, 2.5),
			"sway", new Reach(0.45, 1.7, 1.4),
			"sink", new Reach(0.45, 1.9, 0),
			"cut", new Reach(0.9, 3.2, 3));
	/** Of a gripping one, what stands up out of the water before it arches over. */
	private static final Predicate<String> TRUNK = Pattern.compile("skin_(9|1[0-3])").asMatchPredicate();
	private static final Reach GRIPPING_TRUNK = new Reach(0.45, 0.45, 0.5);

	/** How far the end of a gripping one lies outside its hitbox, towards the boat, in blocks. None of that can be hit. */
	private static final double GRIPPING_END = 2.8;

	private record Reach(double aside, double forward, double above) {
	}

	private final GeometryDefinition geometry = CreatureFiles.geometry(TENTACLE);
	private final Map<String, ActorAnimation> animations = CreatureFiles.animations(TENTACLE);
	private final double width = size("KrakenTentacleEntity::new", 1);
	private final double height = size("KrakenTentacleEntity::new", 2);

	KrakenAssetsTest() throws IOException {
	}

	/* The tentacle */

	@Test
	void everyFaceOfTheTentacleIsPainted() throws IOException {
		BufferedImage texture = CreatureFiles.texture(TENTACLE);
		CreatureFiles.assertEveryParentIsABone(geometry);
		CreatureFiles.assertTextureIsOfTheStatedSize(geometry, texture);
		CreatureFiles.assertEveryFaceHasItsOwnPaintedPart(geometry, texture);
	}

	@Test
	void theTentacleHasTheAnimationsThatItPlays() throws IOException {
		String entity = CreatureFiles.source("main", "entity/KrakenTentacleEntity.java");
		assertEquals(Set.of("sway", "grip"), named("thenLoop\\(\"(\\w+)\"\\)", entity));
		assertEquals(Set.of("rise", "sink", "cut"), named("thenPlayAndHold\\(\"(\\w+)\"\\)", entity));
		assertEquals(Set.of("rise", "sway", "grip", "sink", "cut"), animations.keySet());
		animations.forEach((name, animation) -> {
			assertEquals(Set.of("sway", "grip").contains(name), animation.loop().left().orElse(false), name);
			assertTrue(CreatureFiles.boneNames(geometry).containsAll(animation.boneAnimations().keySet()), name);
		});
	}

	/** So that it does not stop short. */
	@Test
	void itsAnimationsFitTheTimesThatTheyHave() throws IOException {
		String entity = CreatureFiles.source("main", "entity/KrakenTentacleEntity.java");
		double blend = ticks("BLEND_TICKS", entity);
		assertEquals(DEFAULTS.kraken().riseSeconds(), animations.get("rise").animLength(), 1e-6);
		assertTrue(blend * TICK + animations.get("sink").animLength() <= ticks("SINK_TICKS", entity) * TICK + 1e-6);
		assertTrue(ticks("BLEND_TICKS_WHEN_CUT", entity) * TICK + animations.get("cut").animLength()
				<= ticks("CUT_TICKS", entity) * TICK + 1e-6);
	}

	/** Two ticks after it begins to, when hardly any of it is gone yet, there is nothing left of it above the water. */
	@Test
	void doesNotFadeAboveTheWater() throws IOException {
		String entity = CreatureFiles.source("main", "entity/KrakenTentacleEntity.java");
		int fade = ticks("FADE_TICKS", entity);
		assertEquals(0, aboveWater(CreatureFiles.pose(animations.get("sink"),
				(ticks("SINK_TICKS", entity) + 1 - fade - ticks("BLEND_TICKS", entity)) * TICK), ALL).size());
		assertEquals(0, aboveWater(CreatureFiles.pose(animations.get("cut"),
				(ticks("CUT_TICKS", entity) + 1 - fade - ticks("BLEND_TICKS_WHEN_CUT", entity)) * TICK), ALL).size());
	}

	private static int ticks(String name, String source) {
		return Integer.parseInt(named("int " + name + " = (\\d+);", source).iterator().next());
	}

	/** Its last moment is the first of `sway`, and the other way about for a whole turn of a loop. */
	@Test
	void oneAnimationRunsIntoTheNext() {
		assertSamePose(end("rise"), CreatureFiles.pose(animations.get("sway"), 0));
		for (String loop : List.of("sway", "grip")) {
			assertSamePose(end(loop), CreatureFiles.pose(animations.get(loop), 0));
		}
	}

	private Map<String, Change> end(String name) {
		return CreatureFiles.pose(animations.get(name), animations.get(name).animLength());
	}

	private static void assertSamePose(Map<String, Change> one, Map<String, Change> other) {
		one.forEach((bone, change) -> {
			if (bone.startsWith("skin_")) {
				return;
			}
			assertTrue(change.turn().distanceTo(other.get(bone).turn()) < 0.1, bone + " turns with a jerk");
			assertTrue(change.move().distanceTo(other.get(bone).move()) < 0.1, bone + " moves with a jerk");
		});
	}

	@Test
	void comesUpFromUnderTheWaterAndGoesBackThere() {
		assertEquals(0, aboveWater(CreatureFiles.pose(animations.get("rise"), 0), ALL).size());
		assertEquals(0, aboveWater(end("sink"), ALL).size());
		assertEquals(0, aboveWater(end("cut"), ALL).size());
		assertTrue(highest(end("rise")) > 4 && highest(end("rise")) < 5.5);
	}

	/** Whoever aims at what they see must hit it. */
	@Test
	void staysNearItsHitbox() {
		REACHES.forEach((name, reach) -> throughout(name, (moment, pose) -> assertWithin(moment, aboveWater(pose, ALL), reach)));
	}

	/** What lies over the boat cannot be hit, but the trunk of it can. */
	@Test
	void keepsItsTrunkInItsHitboxWhileItGrips() {
		throughout("grip", (moment, pose) -> assertWithin(moment,
				aboveWater(holding(pose, DEFAULTS.kraken().ringRadius()), TRUNK), GRIPPING_TRUNK));
	}

	/** At the usual distance: as far as that and no farther, so that the figure stays true. */
	@Test
	void theEndThatGripsCannotBeHit() {
		List<Double> farthest = new ArrayList<>();
		throughout("grip", (moment, pose) -> farthest.add(aboveWater(holding(pose, DEFAULTS.kraken().ringRadius()), ALL)
				.stream().mapToDouble(corner -> -corner.z / UNITS_PER_BLOCK - width / 2).max().orElseThrow()));
		assertEquals(GRIPPING_END, Collections.max(farthest), 0.1);
	}

	private void assertWithin(String moment, List<Vector3d> corners, Reach reach) {
		for (Vector3d corner : corners) {
			Vector3d at = new Vector3d(corner).div(UNITS_PER_BLOCK);
			assertTrue(Math.abs(at.x) <= width / 2 + reach.aside && at.z <= width / 2 + reach.aside
					&& -at.z <= width / 2 + reach.forward && at.y <= height + reach.above, moment + " reaches " + at);
		}
	}

	/* On the boat */

	/** At the ring radius, at the reach, nearer and between. */
	@Test
	void gripsTheBoatWhereverItIs() {
		for (double off : new double[] {2, 3, DEFAULTS.kraken().ringRadius(), 5, DEFAULTS.kraken().reach()}) {
			throughout("grip", (moment, pose) -> {
				double nearest = boatParts(holding(pose, off), off).mapToDouble(Double::doubleValue).min().orElseThrow();
				assertTrue(nearest < 0.25, moment + " is " + nearest + " from the side of a boat that is " + off + " away");
			});
		}
	}

	/** Its animation is made for the usual distance, so that it looks the same in an editor as in the game. */
	@Test
	void needsNoBendingAtTheUsualDistance() {
		throughout("grip", (moment, pose) -> {
			TentacleReach reach = reach(pose, DEFAULTS.kraken().ringRadius());
			assertTrue(Arrays.stream(reach.turns()).allMatch(turn -> Math.abs(turn) < 0.5), moment);
			assertEquals(pose.get("arm").move().y, reach.lift(), 0.5, moment);
		});
	}

	@Test
	void stretchesTowardsABoatThatIsTooFarOff() {
		Map<String, Change> pose = CreatureFiles.pose(animations.get("grip"), 0);
		assertTrue(Arrays.stream(reach(pose, 16).turns()).allMatch(Double::isFinite));
		double farthest = aboveWater(holding(pose, 16), ALL).stream().mapToDouble(corner -> -corner.z).max().orElseThrow();
		assertTrue(farthest > 8 * UNITS_PER_BLOCK, "only " + farthest);
	}

	/** How far each corner of its last few segments is from the middle of the near side of the boat, in blocks. */
	private Stream<Double> boatParts(Map<String, Change> pose, double off) {
		Vector3d side = new Vector3d(0, BOAT_HEIGHT + TentacleReach.BOAT_RIM,
				-(off - TentacleReach.BOAT_SIDE));
		return CreatureFiles.corners(geometry, pose, Set.of("skin_22", "skin_23")::contains).stream()
				.map(corner -> new Vector3d(corner).div(UNITS_PER_BLOCK).distance(side));
	}

	/** How high the place of a floating boat is over the water that the tentacle stands on. */
	private static final double BOAT_HEIGHT = -0.35;

	private TentacleReach reach(Map<String, Change> pose, double off) {
		double[] joints = segments().mapToDouble(bone -> bone.pivot().y).toArray();
		return TentacleReach.towards(turns(pose), joints, (off - TentacleReach.BOAT_SIDE) * UNITS_PER_BLOCK,
				(BOAT_HEIGHT + TentacleReach.BOAT_RIM) * UNITS_PER_BLOCK);
	}

	private double[] turns(Map<String, Change> pose) {
		return segments().mapToDouble(bone -> pose.getOrDefault(bone.name(), Change.NONE).turn().x).toArray();
	}

	/** A pose as the renderer bends it for a boat this far off. */
	private Map<String, Change> holding(Map<String, Change> pose, double off) {
		TentacleReach reach = reach(pose, off);
		Map<String, Change> bent = new HashMap<>(pose);
		List<String> names = segments().map(GeometryBone::name).toList();
		IntStream.range(0, names.size()).forEach(i -> bent.computeIfPresent(names.get(i),
				(name, change) -> new Change(change.turn().add(reach.turns()[i], 0, 0), change.move())));
		bent.put("arm", new Change(Vec3.ZERO, new Vec3(0, reach.lift(), 0)));
		return bent;
	}

	private Stream<GeometryBone> segments() {
		return Arrays.stream(geometry.bones()).filter(bone -> bone.name().startsWith("segment_"));
	}

	private List<Vector3d> aboveWater(Map<String, Change> pose, Predicate<String> bones) {
		return CreatureFiles.corners(geometry, pose, bones).stream().filter(corner -> corner.y > 0).toList();
	}

	/** The renderer has to know where it ends, and a model does not say. */
	@Test
	void itsLastSegmentIsAsLongAsTheRendererTakesItToBe() {
		GeometryBone last = Arrays.stream(geometry.bones()).filter(bone -> bone.name().startsWith("skin_")).toList().getLast();
		GeometryCube hide = last.cubes()[0];
		assertEquals(KrakenTentacleRenderer.TIP, 2 * (hide.origin().y + hide.size().y / 2 - last.pivot().y), 0.01);
	}

	private double highest(Map<String, Change> pose) {
		return aboveWater(pose, ALL).stream().mapToDouble(corner -> corner.y).max().orElseThrow() / UNITS_PER_BLOCK;
	}

	private interface Check {
		void at(String moment, Map<String, Change> pose);
	}

	private void throughout(String name, Check check) {
		ActorAnimation animation = animations.get(name);
		for (int tick = 0; tick * TICK <= animation.animLength() + 1e-6; tick++) {
			check.at(name + " at tick " + tick + ":", CreatureFiles.pose(animation, tick * TICK));
		}
	}

	/* The body and its shade */

	@Test
	void theBodyAndItsShadeMoveTogether() throws IOException {
		Map<String, ActorAnimation> both = CreatureFiles.animations(SHADOW);
		String entity = CreatureFiles.source("main", "entity/KrakenShadowEntity.java");
		assertEquals(Set.of("swim", "reach", "slack"), named("thenLoop\\(\"(\\w+)\"\\)", entity));
		assertEquals(Set.of("die"), named("thenPlayAndHold\\(\"(\\w+)\"\\)", entity));
		assertEquals(Set.of("swim", "reach", "slack", "die"), both.keySet());
		both.forEach((name, animation) -> assertEquals(!name.equals("die"), animation.loop().left().orElse(false), name));
		// So that it does not stop short, and has come to rest when it is gone.
		assertEquals((ticks("THROE_TICKS", entity) - ticks("THROE_BLEND_TICKS", entity)) * TICK, both.get("die").animLength(), 1e-6);
		Set<String> bones = CreatureFiles.boneNames(CreatureFiles.geometry(SHADOW));
		bones.addAll(CreatureFiles.boneNames(CreatureFiles.geometry(SHADOW_BODY)));
		both.forEach((name, animation) -> assertTrue(bones.containsAll(animation.boneAnimations().keySet()), name));
		for (String shape : List.of(SHADOW, SHADOW_BODY)) {
			CreatureFiles.assertEveryParentIsABone(CreatureFiles.geometry(shape));
		}
	}

	@Test
	void everyFaceOfTheBodyIsPainted() throws IOException {
		GeometryDefinition body = CreatureFiles.geometry(SHADOW_BODY);
		BufferedImage texture = CreatureFiles.texture(SHADOW_BODY);
		CreatureFiles.assertTextureIsOfTheStatedSize(body, texture);
		CreatureFiles.assertEveryFaceHasItsOwnPaintedPart(body, texture);
		// The renderer turns these.
		assertTrue(CreatureFiles.boneNames(body).containsAll(Set.of("body", "head", "mantle_1", "beak_upper", "beak_lower")));
	}

	/** The server finds a place for it by these figures. */
	@Test
	void theBodyTakesNoMoreRoomThanItIsGiven() {
		GeometryDefinition body = CreatureFiles.geometry(SHADOW_BODY);
		Map<String, ActorAnimation> both = CreatureFiles.animations(SHADOW);
		for (int turned : new int[] {0, 1, -1}) {
			for (String name : turned == 0 ? List.of("swim") : List.of("reach", "slack")) {
				ActorAnimation animation = both.get(name);
				for (double time = 0; time <= animation.animLength(); time += 0.25) {
					List<Vector3d> corners = CreatureFiles.corners(body, turned(CreatureFiles.pose(animation, time), turned), ALL);
					double lowest = corners.stream().mapToDouble(corner -> corner.y).min().orElseThrow() / UNITS_PER_BLOCK;
					double front = corners.stream().mapToDouble(corner -> -corner.z).max().orElseThrow() / UNITS_PER_BLOCK;
					assertTrue(lowest >= -(turned == 0 ? KrakenBody.BELOW_SWIMMING : KrakenBody.BELOW) - 0.05,
							"turned " + turned + " it goes " + lowest + " down after " + time);
					assertTrue(front > KrakenBody.LENGTH - 2.5 && front < KrakenBody.LENGTH + 0.3, "turned " + turned + " it is " + front);
				}
			}
		}
	}

	/** Up to the prey, or down to them, and not to the side. */
	@Test
	void itsBeakStaysAtItsPlaceAndPointsToItsPrey() {
		GeometryDefinition body = CreatureFiles.geometry(SHADOW_BODY);
		for (int turned : new int[] {1, -1}) {
			List<Vector3d> beak = CreatureFiles.corners(body, turned(Map.of(), turned), Set.of("beak_upper", "beak_lower")::contains);
			double farthest = beak.stream().mapToDouble(corner -> turned * corner.y).max().orElseThrow() / UNITS_PER_BLOCK;
			assertTrue(farthest > 1 && farthest < 2.2, "it reaches " + farthest + " to its prey");
			assertTrue(beak.stream().allMatch(corner -> Math.hypot(corner.x, corner.z) < 1.5 * UNITS_PER_BLOCK), "it should be in the middle");
		}
	}

	/** What can be hit of it is what is drawn: nothing of the beak stands far out of that, and it is not much larger. */
	@Test
	void itsBeakCanBeHitWhereItIsSeen() {
		GeometryDefinition body = CreatureFiles.geometry(SHADOW_BODY);
		for (int turned : new int[] {1, -1}) {
			double ahead = 0;
			double wide = 0;
			for (double opened : new double[] {0, 0.5, 1}) {
				Map<String, Change> pose = turned(Map.of(), turned);
				pose.put("beak_upper", new Change(new Vec3(KrakenShadowRenderer.UPPER_OPENS * opened, 0, 0), Vec3.ZERO));
				pose.put("beak_lower", new Change(new Vec3(-KrakenShadowRenderer.LOWER_OPENS * opened, 0, 0), Vec3.ZERO));
				for (Vector3d corner : CreatureFiles.corners(body, pose, Set.of("beak_upper", "beak_lower")::contains)) {
					double along = turned * corner.y / UNITS_PER_BLOCK;
					double aside = Math.max(Math.abs(corner.x), Math.abs(corner.z)) / UNITS_PER_BLOCK;
					String where = "turned " + turned + " and " + opened + " open it reaches " + along + " and " + aside;
					assertTrue(along <= KrakenShadowEntity.BEAK_AHEAD + 0.3 && along >= -KrakenShadowEntity.BEAK_BEHIND - 0.5, where);
					assertTrue(aside <= KrakenShadowEntity.BEAK_WIDTH / 2 + 0.3, where);
					ahead = Math.max(ahead, along);
					wide = Math.max(wide, aside);
				}
			}
			assertTrue(ahead > KrakenShadowEntity.BEAK_AHEAD - 0.3, "it only reaches " + ahead);
			assertTrue(wide > KrakenShadowEntity.BEAK_WIDTH / 2 - 0.1, "it is only " + wide + " to each side");
		}
	}

	/** As the renderer turns it. The files' turns are the other way about from the game's. */
	private static Map<String, Change> turned(Map<String, Change> pose, int turned) {
		double up = turned * Math.PI / 2;
		Map<String, Change> all = new HashMap<>(pose);
		all.put("body", new Change(Vec3.ZERO, new Vec3(0, KrakenShadowRenderer.HEAD * (1 - Math.sin(up)),
				-KrakenShadowRenderer.HEAD * Math.cos(up))));
		all.put("head", new Change(new Vec3(turned * 90 - 90, 0, 0), Vec3.ZERO));
		Change mantle = pose.getOrDefault("mantle_1", Change.NONE);
		all.put("mantle_1", new Change(mantle.turn().add(KrakenShadowRenderer.MANTLE_SLOPES * turned, 0, 0), mantle.move()));
		return all;
	}

	/** What overlapped would be darker, and what is darkest at an edge would show that edge. */
	@Test
	void theShadeIsOneFlatShapeWithoutAnEdge() throws IOException {
		GeometryDefinition shadow = CreatureFiles.geometry(SHADOW);
		assertIsOneFlatShape(shadow, CreatureFiles.texture(SHADOW));
		try (var spread = getClass().getResourceAsStream("/assets/eldritchhorror/textures/entity/kraken_shadow_reach.png")) {
			assertIsOneFlatShape(shadow, ImageIO.read(spread));
		}
	}

	private static void assertIsOneFlatShape(GeometryDefinition shadow, BufferedImage texture) {
		CreatureFiles.assertTextureIsOfTheStatedSize(shadow, texture);
		double end = Double.NEGATIVE_INFINITY;
		int darkest = 0;
		for (GeometryBone bone : shadow.bones()) {
			for (GeometryCube cube : CreatureFiles.cubes(bone)) {
				assertEquals(0, cube.size().y, bone.name());
				assertTrue(cube.origin().z >= end, bone.name() + " overlaps the one before it");
				end = cube.origin().z + cube.size().z;
				GeometryUvMapping uv = cube.uv().uvFaceMapping().orElseThrow();
				assertArrayEquals(new Object[] {null, null}, new Object[] {uv.fromDirection(Direction.DOWN),
						uv.fromDirection(Direction.NORTH)}, bone.name() + " has more than an upper side");
				GeometryUvMappingDetails top = uv.fromDirection(Direction.UP);
				int right = (int) (top.uv().u() + top.uvSize().u()) - 1;
				for (int y = (int) (top.uv().v() + top.uvSize().v()); y < top.uv().v(); y++) {
					assertEquals(0, alpha(texture, 0, y), bone.name() + " has an edge");
					assertEquals(0, alpha(texture, right, y), bone.name() + " has an edge");
					for (int x = 0; x <= right; x++) {
						darkest = Math.max(darkest, alpha(texture, x, y));
					}
				}
			}
		}
		assertTrue(darkest > 100 && darkest < 230, "the darkest of it is " + darkest + " of 255");
	}

	private static int alpha(BufferedImage texture, int x, int y) {
		return texture.getRGB(x, y) >>> 24;
	}

	/* The rest */

	private static Set<String> named(String pattern, String source) {
		return Pattern.compile(pattern).matcher(source).results().map(match -> match.group(1)).collect(Collectors.toSet());
	}

	/** The width or height of a hitbox, from the source of its type: registering it takes a running game. */
	private static double size(String entity, int which) throws IOException {
		String types = CreatureFiles.source("main", "entity/ModEntities.java");
		Matcher sized = Pattern.compile("sized\\(([\\d.]+)F, ([\\d.]+)F\\)").matcher(types.substring(types.indexOf(entity)));
		assertTrue(sized.find());
		return Double.parseDouble(sized.group(which));
	}

	/** The entry point only runs inside a whole client, so this reads its source. */
	@Test
	void clientRegistersTheRenderers() throws IOException {
		String client = CreatureFiles.source("client", "client/EldritchHorrorClient.java");
		for (String renderer : List.of("KRAKEN_TENTACLE,\\s*KrakenTentacleRenderer::new", "KRAKEN_SHADOW,\\s*KrakenShadowRenderer::new")) {
			assertTrue(Pattern.compile("EntityRenderers\\.register\\([^;]*ModEntities\\." + renderer + "\\)").matcher(client).find(),
					renderer);
		}
	}

	/** Each sound that the kraken makes has a subtitle, and recordings in one channel, as the game can place only those. */
	@Test
	void itsSoundsAreThere() throws IOException {
		String language = resource("lang/en_us.json");
		String credits = Files.readString(Path.of("CREDITS.md"));
		for (var sound : ITS_RECORDINGS.entrySet()) {
			assertTrue(language.contains("\"subtitles.eldritchhorror." + sound.getKey() + "\""), sound.getKey());
			assertEquals(sound.getValue(), recordingsOf(sound.getKey()), sound.getKey());
			for (String recording : sound.getValue()) {
				assertEquals(1, channels(recording), recording);
				assertTrue(Pattern.compile("sounds/" + recording + "\\.ogg` \\| [^\n]*CC0").matcher(credits).find(), recording);
			}
		}
	}

	/** Or running it would put placeholders in the place of the recordings. */
	@Test
	void theToolForPlaceholderSoundsLeavesItsRecordingsAlone() throws IOException {
		assertFalse(Files.readString(Path.of("tools/make_placeholder_sounds.py")).contains("write(\"kraken"));
	}

	/** The files that the game picks from for this sound. */
	private List<String> recordingsOf(String sound) throws IOException {
		return JsonParser.parseString(resource("sounds.json")).getAsJsonObject().getAsJsonObject(sound).getAsJsonArray("sounds")
				.asList().stream().map(file -> file.getAsString().replace("eldritchhorror:", "")).toList();
	}

	/** As the first header in an Ogg Vorbis file has it. */
	private int channels(String recording) throws IOException {
		try (var file = getClass().getResourceAsStream("/assets/eldritchhorror/sounds/" + recording + ".ogg")) {
			assertNotNull(file, recording);
			String start = new String(file.readNBytes(64), StandardCharsets.ISO_8859_1);
			int header = start.indexOf("\u0001vorbis");
			assertTrue(start.startsWith("OggS") && header > 0, recording + " should be Ogg Vorbis");
			return start.charAt(header + "\u0001vorbis".length() + Integer.BYTES);
		}
	}

	private static List<String> numbered(String name, int count) {
		return IntStream.rangeClosed(1, count).mapToObj(number -> name + "_" + number).toList();
	}

	private String resource(String path) throws IOException {
		try (var file = getClass().getResourceAsStream("/assets/eldritchhorror/" + path)) {
			return new String(file.readAllBytes(), StandardCharsets.UTF_8);
		}
	}
}
