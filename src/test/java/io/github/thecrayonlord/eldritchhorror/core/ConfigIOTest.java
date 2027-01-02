package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigIOTest {
	@TempDir
	Path dir;

	private final List<String> warnings = new ArrayList<>();

	private HorrorConfig load(String contents) throws IOException {
		Path file = dir.resolve("eldritchhorror.json");
		Files.writeString(file, contents);
		HorrorConfig config = ConfigIO.load(file, warnings::add);
		assertEquals(contents, Files.readString(file), "the player's file must be left alone");
		return config;
	}

	@Test
	void loadMissingFileWritesDefaults() throws IOException {
		Path file = dir.resolve("config").resolve("eldritchhorror.json");
		assertEquals(HorrorConfig.defaults(), ConfigIO.load(file, warnings::add));
		assertEquals(HorrorConfig.defaults(), new Gson().fromJson(Files.readString(file), HorrorConfig.class));
		assertEquals(List.of(), warnings);
	}

	@Test
	void loadGarbageReturnsDefaults() throws IOException {
		assertEquals(HorrorConfig.defaults(), load("{\"groupRadius\": \"cat\""));
		assertEquals(1, warnings.size());
	}

	@Test
	void loadNonObjectReturnsDefaults() throws IOException {
		for (String contents : List.of("", "[1, 2]", "cat", "null")) {
			warnings.clear();
			assertEquals(HorrorConfig.defaults(), load(contents), contents);
			assertEquals(1, warnings.size(), contents);
		}
	}

	@Test
	void loadUnreadablePathReturnsDefaults() {
		assertEquals(HorrorConfig.defaults(), ConfigIO.load(dir, warnings::add));
		assertEquals(1, warnings.size());
	}

	@Test
	void loadIgnoresUnknownKeys() throws IOException {
		HorrorConfig config = load("{\"groupRadius\": 64, \"favouriteColour\": \"green\"}");
		assertEquals(64, config.nights().groupRadius());
		assertEquals(List.of(), warnings);
	}

	@Test
	void loadPartialFileKeepsOtherDefaults() throws IOException {
		HorrorConfig config = load("{\"restoreSleep\": 10}");
		assertEquals(10, config.sanity().restoreSleep());
		assertEquals(128, config.nights().groupRadius());
		assertEquals(HorrorConfig.defaults().nights().stageThresholds(), config.nights().stageThresholds());
		assertEquals(List.of(), warnings);
	}

	@Test
	void stepOneFileKeepsItsValuesAndGainsTheNewOnes() throws IOException {
		HorrorConfig config = load("{\"omenRadius\": 20}");
		assertEquals(20, config.nights().omenRadius());
		assertEquals(20, config.stranger().minMinutes());
		assertEquals(List.of(), warnings);
	}

	@Test
	void stepTwoFileKeepsItsValuesAndGainsTheNewOnes() throws IOException {
		JsonObject json = new Gson().toJsonTree(HorrorConfig.defaults()).getAsJsonObject();
		List.copyOf(json.keySet()).stream().filter(name -> name.startsWith("deepOne")).forEach(json::remove);
		json.addProperty("omenRadius", 20);
		json.addProperty("gauntMinSeconds", 100);
		HorrorConfig config = load(json.toString());
		assertEquals(20, config.nights().omenRadius());
		assertEquals(100, config.gaunt().minSeconds());
		assertEquals(2, config.deepOne().fromStage());
		assertEquals(0.15, config.deepOne().grudgeHaste());
		assertEquals(List.of(), warnings);
	}

	/** As one of the first builds of step 3 wrote it, with two settings that there are no more. */
	@Test
	void aFileWithSettingsThatAreGoneKeepsItsValuesAndGainsTheNewOnes() throws IOException {
		HorrorConfig config = load("{\"krakenPullDepth\": 20, \"krakenHoldSeconds\": 30, \"krakenPullSpeed\": 0.5}");
		assertEquals(0.5, config.kraken().pullSpeed());
		assertEquals(14, config.kraken().beakDepth());
		assertEquals(6, config.kraken().biteDamage());
		assertEquals(List.of(), warnings);
	}

	/** As it was written before the kraken could be killed or warded off. */
	@Test
	void aFileWithoutTheFloatAndTheKillGainsThem() throws IOException {
		JsonObject json = new Gson().toJsonTree(HorrorConfig.defaults()).getAsJsonObject();
		List.copyOf(json.keySet()).stream().filter(name -> name.startsWith("wardingFloat") || name.startsWith("krakenKill")
				|| name.startsWith("krakenInk")).forEach(json::remove);
		List.of("krakenHealth", "krakenGuardedFactor", "krakenExposedSeconds").forEach(json::remove);
		json.addProperty("krakenBiteDamage", 3);
		HorrorConfig config = load(json.toString());
		assertEquals(3, config.kraken().biteDamage());
		assertEquals(20, config.wardingFloat().minutes());
		assertEquals(430, config.krakenFight().health());
		assertEquals(5, config.krakenFight().killQuietDays());
		assertEquals(List.of(), warnings);
	}

	/** As step 3 wrote it, when the kraken came back whole every time. */
	@Test
	void aFileWithoutTheKrakensWoundsGainsThem() throws IOException {
		JsonObject json = new Gson().toJsonTree(HorrorConfig.defaults()).getAsJsonObject();
		List.of("krakenWoundHealDays", "krakenWoundKeepShare").forEach(json::remove);
		json.addProperty("krakenSilhouetteDepth", 30);
		HorrorConfig config = load(json.toString());
		assertEquals(30, config.kraken().silhouetteDepth());
		assertEquals(3.0, config.kraken().woundHealDays());
		assertEquals(0.5, config.kraken().woundKeepShare());
		assertEquals(List.of(), warnings);
	}

	/** As step 3 wrote it, when the screecher never forgot and fire did nothing to it. */
	@Test
	void aSettingsFileWithFourKeepsFour() throws IOException {
		JsonObject json = new Gson().toJsonTree(HorrorConfig.defaults()).getAsJsonObject();
		List.of("screecherFireFactor", "otherDimensionNightRate").forEach(json::remove);
		json.addProperty("screecherMaxAdaptations", 4);
		json.addProperty("screecherAdaptResist", 0.4);
		HorrorConfig config = load(json.toString());
		assertEquals(4, config.screecher().maxAdaptations());
		assertEquals(0.4, config.screecher().adaptResist());
		assertEquals(0.25, config.screecher().fireFactor());
		assertEquals(0.25, config.nights().otherDimensionNightRate());
		assertEquals(List.of(), warnings);
	}

	@Test
	void loadWarnsOnceForEachCrossedStrangerPair() throws IOException {
		for (String bad : List.of("{\"strangerMinMinutes\": 30, \"strangerMaxMinutes\": 25}",
				"{\"strangerSlipDistance\": 25}", "{\"strangerVanishDistance\": 19}", "{\"strangerWindowVanishDistance\": 11}")) {
			warnings.clear();
			assertEquals(HorrorConfig.defaults(), load(bad), bad);
			assertEquals(1, warnings.size(), bad);
		}
	}

	@Test
	void loadReplacesNumbersTooLargeForADouble() throws IOException {
		for (String huge : List.of("1e999", "-1e999")) {
			warnings.clear();
			HorrorConfig config = load("{\"screecherDriveOffDamage\": " + huge + ", \"groupRadius\": 64}");
			assertEquals(150, config.screecher().driveOffDamage(), huge);
			assertEquals(64, config.nights().groupRadius(), huge);
			assertEquals(1, warnings.size(), huge);
			assertTrue(warnings.get(0).contains("screecherDriveOffDamage"), huge);
		}
	}

	@Test
	void loadReplacesCrossedNightLimits() throws IOException {
		HorrorConfig config = load("{\"screecherMinNights\": 20, \"screecherMaxNights\": 12, \"groupRadius\": 64}");
		assertEquals(8, config.screecher().minNights());
		assertEquals(15, config.screecher().maxNights());
		assertEquals(64, config.nights().groupRadius());
		assertEquals(1, warnings.size());
	}

	@Test
	void loadFileWithEveryFieldNonsenseGivesDefaultsAndWarnsOnce() throws IOException {
		for (String nonsense : List.of("\"cat\"", "-1")) {
			warnings.clear();
			JsonObject json = new Gson().toJsonTree(HorrorConfig.defaults()).getAsJsonObject();
			for (String name : List.copyOf(json.keySet())) {
				json.add(name, JsonParser.parseString(nonsense));
			}
			assertEquals(HorrorConfig.defaults(), load(json.toString()), nonsense);
			assertEquals(1, warnings.size(), nonsense);
		}
	}

	@Test
	void loadReplacesOnlyBadFieldsAndWarnsOnce() throws IOException {
		HorrorConfig config = load("""
				{
					"groupRadius": "cat",
					"darkLightLevel": 2.5,
					"screecherMinNights": 99999999999,
					"sanityMax": -1,
					"undergroundWeight": null,
					"stageThresholds": [1, "two", 3, 4, 5, 6],
					"restoreSleep": 10
				}""");
		assertEquals(128, config.nights().groupRadius());
		assertEquals(7, config.sanity().darkLightLevel());
		assertEquals(8, config.screecher().minNights());
		assertEquals(100, config.sanity().sanityMax());
		assertEquals(0.25, config.nights().undergroundWeight());
		assertEquals(HorrorConfig.defaults().nights().stageThresholds(), config.nights().stageThresholds());
		assertEquals(10, config.sanity().restoreSleep());
		assertEquals(1, warnings.size());
		for (String field : List.of("groupRadius", "darkLightLevel", "screecherMinNights", "sanityMax",
				"undergroundWeight", "stageThresholds")) {
			assertTrue(warnings.get(0).contains(field), field);
		}
	}

	@Test
	void loadReadsYesAndNo() throws IOException {
		assertTrue(load("{\"screecherShunsFire\": true}").screecher().shunsFire());
		assertEquals(List.of(), warnings);
		for (String bad : List.of("1", "\"true\"", "null", "[true]")) {
			warnings.clear();
			assertEquals(HorrorConfig.defaults(), load("{\"screecherShunsFire\": " + bad + "}"), bad);
			assertEquals(1, warnings.size(), bad);
			assertTrue(warnings.get(0).contains("screecherShunsFire"), bad);
		}
	}
}
