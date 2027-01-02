package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

/**
 * The settings-step-3 files were written by the last build whose settings had no groups: its defaults, a file in which
 * every setting is changed, and what it made of the one with bad values, which was written by hand.
 */
class SettingsFileTest {
	private static final int SETTINGS_OF_STEP_3 = 183;
	/** Java allows a constructor 255, and every later setting needs one or two. */
	private static final int MAX_SLOTS = 200;
	private static final Gson GSON = new Gson();
	private static final Gson PRETTY = new GsonBuilder().setPrettyPrinting().create();

	@TempDir
	Path dir;

	private final List<String> warnings = new ArrayList<>();

	private static byte[] resource(String name) throws IOException {
		try (InputStream in = SettingsFileTest.class.getResourceAsStream("/" + name)) {
			return in.readAllBytes();
		}
	}

	private static String text(String name) throws IOException {
		return new String(resource(name), StandardCharsets.UTF_8);
	}

	private static JsonObject stepThreeDefaults() throws IOException {
		return GSON.fromJson(text("settings-step-3.json"), JsonObject.class);
	}

	private HorrorConfig load(String name) throws IOException {
		Path file = dir.resolve(name);
		Files.write(file, resource(name));
		return ConfigIO.load(file, warnings::add);
	}

	/** The config as it is written, with only the settings of step 3, in the order in which they are written. */
	private static String oldSettings(HorrorConfig config) throws IOException {
		JsonObject written = GSON.toJsonTree(config).getAsJsonObject();
		JsonObject old = new JsonObject();
		JsonObject stepThree = stepThreeDefaults();
		written.entrySet().stream().filter(entry -> stepThree.has(entry.getKey()))
				.forEach(entry -> old.add(entry.getKey(), entry.getValue()));
		return PRETTY.toJson(old);
	}

	/** Only until a setting is added. {@link #oldKeysKeepTheirOrderAndValues} holds after that too. */
	@Test
	void defaultsAreWrittenAsBefore() throws IOException {
		Path file = dir.resolve("eldritchhorror.json");
		ConfigIO.load(file, warnings::add);
		assertArrayEquals(resource("settings-step-3.json"), Files.readAllBytes(file));
		assertEquals(List.of(), warnings);
	}

	@Test
	void oldKeysKeepTheirOrderAndValues() throws IOException {
		assertEquals(SETTINGS_OF_STEP_3, stepThreeDefaults().size());
		assertEquals(text("settings-step-3.json"), oldSettings(HorrorConfig.defaults()));
	}

	@Test
	void everySettingHasOneKey() {
		List<String> written = List.copyOf(GSON.toJsonTree(HorrorConfig.defaults()).getAsJsonObject().keySet());
		assertEquals(written, List.copyOf(SettingsFile.keys().keySet()));
		assertEquals(SETTINGS_OF_STEP_3, written.size());
		assertEquals(SETTINGS_OF_STEP_3, Arrays.stream(HorrorConfig.class.getRecordComponents())
				.mapToInt(group -> group.getType().getRecordComponents().length).sum());
	}

	/** Every setting in the file is another than its default, and some numbers are written with an exponent. */
	@Test
	void aChangedFileFromStepThreeIsReadAndWrittenAsBefore() throws IOException {
		HorrorConfig config = load("settings-step-3-changed.json");
		assertEquals(text("settings-step-3-changed.json"), oldSettings(config));
		JsonObject defaults = stepThreeDefaults();
		JsonObject changed = GSON.toJsonTree(config).getAsJsonObject();
		for (String key : defaults.keySet()) {
			assertNotEquals(defaults.get(key), changed.get(key), key);
		}
		assertEquals(List.of(), warnings);
	}

	@Test
	void badValuesFromStepThreeAreMendedAsBefore() throws IOException {
		assertEquals(text("settings-step-3-bad-mended.json"), oldSettings(load("settings-step-3-bad.json")));
		assertEquals(List.of("Bad values in " + dir.resolve("settings-step-3-bad.json") + " for undergroundWeight, "
				+ "groupRadius, darkLightLevel, screecherMinNights, screecherDriveOffDamage, krakenHealth, "
				+ "stageThresholds, omenRadius, tier2Below, drainSeeingHorror, falseSoundMinSeconds, "
				+ "falseSoundMaxSeconds, phantomVanishDistance, screecherMinNightsFloor, screecherReach, "
				+ "screecherSinewMin, strangerMinMinutes, strangerSlipDistance, strangerWindowChance, gauntHealth, "
				+ "gauntCarryMinDistance, deepOneCapRadius, deepOneShoreDistance, deepOneSpawnMinDistance, "
				+ "deepOneGrudgeHaste, krakenRingRadius, krakenReach, krakenEscapeDistance, krakenSwimMinSeconds, "
				+ "wardingFloatRadius, krakenInkMin, krakenKillRadius; using their defaults"), warnings);
	}

	/** Each setting alone, changed by a little or to the nearest that its neighbours allow. */
	@TestFactory
	Stream<DynamicTest> aFileFromStepThreeLoadsToTheSameValues() throws IOException {
		JsonObject defaults = stepThreeDefaults();
		return defaults.keySet().stream().map(key -> DynamicTest.dynamicTest(key, () -> {
			JsonObject expected = defaults.deepCopy();
			HorrorConfig config;
			if (key.equals("stageThresholds")) {
				JsonArray other = GSON.fromJson("[4, 9, 21, 36, 52, 80]", JsonArray.class);
				expected.add(key, other);
				config = GSON.fromJson(expected, HorrorConfig.class).sanitized();
				assertEquals(List.of(4, 9, 21, 36, 52, 80), config.nights().stageThresholds());
			} else {
				Number other = otherLegalValue(key, defaults.get(key));
				expected.addProperty(key, other);
				config = TestConfigs.with(key, other);
				assertEquals(other, valueUnder(key, config));
			}
			assertEquals(PRETTY.toJson(expected), oldSettings(config));
		}));
	}

	private static Number otherLegalValue(String key, JsonElement given) {
		double value = given.getAsDouble();
		boolean whole = SettingsFile.keys().get(key) == int.class;
		for (int step : new int[] {1, -1}) {
			Number other = whole ? (Number) (given.getAsInt() + step) : (Number) (value * (1 + step / 100.0));
			if (valueUnder(key, TestConfigs.with(key, other)).equals(other)) {
				return other;
			}
		}
		throw new AssertionError("No other legal value found for " + key);
	}

	/** The value as a caller reads it from its group, found without the code under test. */
	private static Object valueUnder(String key, HorrorConfig config) {
		List<Object> found = new ArrayList<>();
		for (RecordComponent group : HorrorConfig.class.getRecordComponents()) {
			String prefix = switch (group.getName()) {
				case "nights", "sanity", "falseSenses" -> "";
				case "krakenFight" -> "kraken";
				default -> group.getName();
			};
			for (RecordComponent setting : group.getType().getRecordComponents()) {
				String name = setting.getName();
				String wanted = prefix.isEmpty() ? name : prefix + name.substring(0, 1).toUpperCase() + name.substring(1);
				if (key.equals(wanted)) {
					try {
						found.add(setting.getAccessor().invoke(group.getAccessor().invoke(config)));
					} catch (ReflectiveOperationException e) {
						throw new AssertionError(e);
					}
				}
			}
		}
		assertEquals(1, found.size(), key);
		return found.getFirst();
	}

	@Test
	void aMissingOrNullKeyReadsAsZero() {
		HorrorConfig empty = GSON.fromJson("{\"groupRadius\": null, \"favouriteColour\": [1]}", HorrorConfig.class);
		assertEquals(0, empty.nights().groupRadius());
		assertEquals(0.0, empty.krakenFight().guardedFactor());
		assertNull(empty.nights().stageThresholds());
	}

	@Test
	void keysCannotBeChanged() {
		assertThrows(UnsupportedOperationException.class, () -> SettingsFile.keys().clear());
	}

	@Test
	void noGroupIsNearTheLimit() {
		assertTrue(slots(HorrorConfig.class) <= MAX_SLOTS);
		for (RecordComponent group : HorrorConfig.class.getRecordComponents()) {
			assertTrue(slots(group.getType()) <= MAX_SLOTS, group.getName());
		}
	}

	/** What its constructor takes of the 255 that Java allows, besides the one for the object itself. */
	private static int slots(Class<?> group) {
		return Arrays.stream(group.getRecordComponents()).map(RecordComponent::getType)
				.mapToInt(type -> type == double.class || type == long.class ? 2 : 1).sum();
	}
}
