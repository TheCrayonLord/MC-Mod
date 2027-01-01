package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class HorrorConfigTest {
	private static final Gson GSON = new Gson();

	/** The defaults with the fields given as JSON replaced, sanitized. */
	private static HorrorConfig sanitizedWith(String overrides) {
		JsonObject json = GSON.toJsonTree(HorrorConfig.defaults()).getAsJsonObject();
		GSON.fromJson(overrides, JsonObject.class).entrySet()
				.forEach(entry -> json.add(entry.getKey(), entry.getValue()));
		return GSON.fromJson(json, HorrorConfig.class).sanitized();
	}

	@Test
	void defaultsMatchSpec() {
		HorrorConfig c = HorrorConfig.defaults();
		assertEquals(List.of(5, 10, 20, 35, 50, 75), c.stageThresholds());
		assertEquals(0.25, c.undergroundWeight());
		assertEquals(0.25, c.otherDimensionWeight());
		assertEquals(128, c.groupRadius());
		assertEquals(32, c.omenRadius());
		assertEquals(100, c.sanityMax());
		assertEquals(70, c.tier1Below());
		assertEquals(40, c.tier2Below());
		assertEquals(20, c.tier3Below());
		assertEquals(1.5, c.drainNightOutdoors());
		assertEquals(1.0, c.drainDarkUnderground());
		assertEquals(6.0, c.drainSeeingHorror());
		assertEquals(0.6, c.restoreDaylight());
		assertEquals(0.5, c.restoreFirelight());
		assertEquals(35, c.restoreSleep());
		assertEquals(7, c.darkLightLevel());
		assertEquals(12, c.fireLightLevel());
		assertEquals(60, c.falseSoundMinSeconds());
		assertEquals(180, c.falseSoundMaxSeconds());
		assertEquals(8, c.falseSoundDistance());
		assertEquals(240, c.falseScreechMinSeconds());
		assertEquals(600, c.falseScreechMaxSeconds());
		assertEquals(48, c.falseScreechDistance());
		assertEquals(180, c.phantomMinSeconds());
		assertEquals(480, c.phantomMaxSeconds());
		assertEquals(16, c.phantomMinDistance());
		assertEquals(32, c.phantomMaxDistance());
		assertEquals(6, c.phantomVanishDistance());
		assertEquals(2, c.phantomStareSeconds());
		assertEquals(400, c.phantomLifetimeTicks());
		assertEquals(1, c.screecherFirstVisitMinNights());
		assertEquals(3, c.screecherFirstVisitMaxNights());
		assertEquals(8, c.screecherMinNights());
		assertEquals(15, c.screecherMaxNights());
		assertEquals(0.5, c.screecherDodgedFactor());
		assertEquals(3, c.screecherMinNightsFloor());
		assertEquals(0, c.screecherFirstScreechSeconds());
		assertEquals(75, c.screecherSecondScreechSeconds());
		assertEquals(150, c.screecherArrivalSeconds());
		assertEquals(48, c.screecherSpawnDistance());
		assertEquals(16, c.screecherSpawnSearchRadius());
		assertEquals(5, c.screecherSpawnRetries());
		assertEquals(2, c.screecherSpawnRetrySeconds());
		assertEquals(64, c.screecherSleepBlockRadius());
		assertEquals(150, c.screecherDriveOffDamage());
		assertEquals(0.5, c.screecherAdaptResist());
		assertEquals(4, c.screecherMaxAdaptations());
		assertEquals(0.05, c.screecherSpeedPerReturn());
		assertEquals(0.3, c.screecherMaxSpeedBonus());
		assertEquals(48, c.screecherSightRange());
		assertEquals(4.5, c.screecherReach());
		assertEquals(9.0, c.screecherAttackDamage());
		assertEquals(0.5, c.screecherArmourPiercingShare());
		assertEquals(5, c.screecherShieldDisableSeconds());
		assertEquals(1.0, c.screecherAttackSeconds());
		assertEquals(0.36, c.screecherBaseSpeed());
		assertEquals(10, c.screecherLeaveSeconds());
		assertEquals(1, c.screecherSinewMin());
		assertEquals(2, c.screecherSinewMax());
	}

	@Test
	void defaultsSurviveSanitizing() {
		assertEquals(HorrorConfig.defaults(), HorrorConfig.defaults().sanitized());
	}

	@Test
	void sanitizedKeepsGoodValues() {
		HorrorConfig c = sanitizedWith("{\"groupRadius\": 64, \"restoreSleep\": 0, \"stageThresholds\": [1,2,3,4,5,6]}");
		assertEquals(64, c.groupRadius());
		assertEquals(0, c.restoreSleep());
		assertEquals(List.of(1, 2, 3, 4, 5, 6), c.stageThresholds());
	}

	@Test
	void sanitizedReplacesBadValues() {
		assertEquals(128, sanitizedWith("{\"groupRadius\": -5}").groupRadius());
		assertEquals(32, sanitizedWith("{\"omenRadius\": 0}").omenRadius());
		assertEquals(100, sanitizedWith("{\"sanityMax\": 0}").sanityMax());
		assertEquals(1.5, sanitizedWith("{\"drainNightOutdoors\": -1}").drainNightOutdoors());
		assertEquals(7, sanitizedWith("{\"darkLightLevel\": 16}").darkLightLevel());
		assertEquals(60, sanitizedWith("{\"falseSoundMinSeconds\": 0}").falseSoundMinSeconds());
		assertEquals(8, sanitizedWith("{\"falseSoundDistance\": 0}").falseSoundDistance());
		assertEquals(600, sanitizedWith("{\"falseScreechMaxSeconds\": -1}").falseScreechMaxSeconds());
		assertEquals(48, sanitizedWith("{\"falseScreechDistance\": -48}").falseScreechDistance());
		assertEquals(2, sanitizedWith("{\"phantomStareSeconds\": 0}").phantomStareSeconds());
		assertEquals(400, sanitizedWith("{\"phantomLifetimeTicks\": -1}").phantomLifetimeTicks());
		assertEquals(0.5, sanitizedWith("{\"screecherAdaptResist\": 1.5}").screecherAdaptResist());
		assertEquals(0.5, sanitizedWith("{\"screecherDodgedFactor\": 0}").screecherDodgedFactor());
		assertEquals(150, sanitizedWith("{\"screecherDriveOffDamage\": 1e999}").screecherDriveOffDamage());
		assertEquals(5, sanitizedWith("{\"screecherSpawnRetries\": -1}").screecherSpawnRetries());
		assertEquals(2, sanitizedWith("{\"screecherSpawnRetrySeconds\": 0}").screecherSpawnRetrySeconds());
		assertEquals(4.5, sanitizedWith("{\"screecherReach\": 0}").screecherReach());
		assertEquals(4.5, sanitizedWith("{\"screecherReach\": 16.5}").screecherReach());
		assertEquals(16, sanitizedWith("{\"screecherReach\": 16}").screecherReach());
		assertEquals(9.0, sanitizedWith("{\"screecherAttackDamage\": -1}").screecherAttackDamage());
		assertEquals(0.5, sanitizedWith("{\"screecherArmourPiercingShare\": 1.1}").screecherArmourPiercingShare());
		assertEquals(0.5, sanitizedWith("{\"screecherArmourPiercingShare\": -0.1}").screecherArmourPiercingShare());
		assertEquals(0, sanitizedWith("{\"screecherArmourPiercingShare\": 0}").screecherArmourPiercingShare());
		assertEquals(1, sanitizedWith("{\"screecherArmourPiercingShare\": 1}").screecherArmourPiercingShare());
		assertEquals(5, sanitizedWith("{\"screecherShieldDisableSeconds\": -1}").screecherShieldDisableSeconds());
		assertEquals(0, sanitizedWith("{\"screecherShieldDisableSeconds\": 0}").screecherShieldDisableSeconds());
		assertEquals(1.0, sanitizedWith("{\"screecherAttackSeconds\": 0}").screecherAttackSeconds());
		assertEquals(0.36, sanitizedWith("{\"screecherBaseSpeed\": 1e999}").screecherBaseSpeed());
		assertEquals(10, sanitizedWith("{\"screecherLeaveSeconds\": 0}").screecherLeaveSeconds());
	}

	/** The smaller of each pair needs no limit of its own, as it may not be above the larger. */
	@ParameterizedTest
	@CsvSource({
			"groupRadius, 1024", "omenRadius, 128", "falseSoundMaxSeconds, 86400", "falseSoundDistance, 1024",
			"falseScreechMaxSeconds, 86400", "falseScreechDistance, 1024", "phantomMaxSeconds, 86400",
			"phantomMaxDistance, 64", "phantomStareSeconds, 86400", "phantomLifetimeTicks, 1728000",
			"screecherArrivalSeconds, 86400", "screecherSpawnDistance, 128", "screecherSpawnSearchRadius, 32",
			"screecherSpawnRetrySeconds, 86400", "screecherSleepBlockRadius, 1024", "screecherSightRange, 128",
			"screecherReach, 16", "screecherShieldDisableSeconds, 86400", "screecherAttackSeconds, 86400",
			"screecherLeaveSeconds, 86400"})
	void sanitizedReplacesValuesAboveTheirLimit(String field, int limit) {
		JsonObject atLimit = GSON.toJsonTree(sanitizedWith("{\"" + field + "\": " + limit + "}")).getAsJsonObject();
		assertEquals(limit, atLimit.get(field).getAsInt());
		assertEquals(HorrorConfig.defaults(), sanitizedWith("{\"" + field + "\": " + (limit + 1) + "}"));
		assertEquals(HorrorConfig.defaults(), sanitizedWith("{\"" + field + "\": " + Integer.MAX_VALUE + "}"));
	}

	@Test
	void sanitizedReplacesBadStageThresholds() {
		List<Integer> defaults = HorrorConfig.defaults().stageThresholds();
		for (String bad : List.of("[5,10,10,35,50,75]", "[10,5,20,35,50,75]", "[0,10,20,35,50,75]",
				"[5,10,20]", "[5,null,20,35,50,75]", "null")) {
			assertEquals(defaults, sanitizedWith("{\"stageThresholds\": " + bad + "}").stageThresholds(), bad);
		}
	}

	@Test
	void sanitizedResetsBothNightLimitsWhenCrossed() {
		HorrorConfig c = sanitizedWith("{\"screecherMinNights\": 20, \"screecherMaxNights\": 12, \"groupRadius\": 64}");
		assertEquals(8, c.screecherMinNights());
		assertEquals(15, c.screecherMaxNights());
		assertEquals(64, c.groupRadius());
	}

	@Test
	void sanitizedResetsFirstVisitNightsWhenCrossed() {
		for (String bad : List.of("{\"screecherFirstVisitMinNights\": 4}", "{\"screecherFirstVisitMinNights\": 0}",
				"{\"screecherFirstVisitMaxNights\": 0}",
				"{\"screecherFirstVisitMinNights\": 6, \"screecherFirstVisitMaxNights\": 5}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		HorrorConfig late = sanitizedWith("{\"screecherFirstVisitMinNights\": 20, \"screecherFirstVisitMaxNights\": 20}");
		assertEquals(20, late.screecherFirstVisitMinNights());
		assertEquals(20, late.screecherFirstVisitMaxNights());
	}

	@Test
	void sanitizedResetsFalseSoundTimesWhenCrossed() {
		for (String bad : List.of("{\"falseSoundMinSeconds\": 181}", "{\"falseSoundMaxSeconds\": 59}",
				"{\"falseScreechMinSeconds\": 601}", "{\"falseScreechMaxSeconds\": 239}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		HorrorConfig together = sanitizedWith("{\"falseSoundMinSeconds\": 90, \"falseSoundMaxSeconds\": 90}");
		assertEquals(90, together.falseSoundMinSeconds());
		assertEquals(90, together.falseSoundMaxSeconds());
	}

	@Test
	void sanitizedResetsPhantomTimesWhenCrossed() {
		for (String bad : List.of("{\"phantomMinSeconds\": 481}", "{\"phantomMaxSeconds\": 179}",
				"{\"phantomMinSeconds\": 0}", "{\"phantomMaxSeconds\": -1}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		HorrorConfig together = sanitizedWith("{\"phantomMinSeconds\": 200, \"phantomMaxSeconds\": 200}");
		assertEquals(200, together.phantomMinSeconds());
		assertEquals(200, together.phantomMaxSeconds());
	}

	@Test
	void sanitizedResetsPhantomDistancesWhenOutOfOrder() {
		for (String bad : List.of("{\"phantomVanishDistance\": 16}", "{\"phantomMinDistance\": 32}",
				"{\"phantomMaxDistance\": 10}", "{\"phantomVanishDistance\": 0}", "{\"phantomMinDistance\": -1}",
				"{\"phantomMaxDistance\": 0}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		HorrorConfig close = sanitizedWith(
				"{\"phantomVanishDistance\": 1, \"phantomMinDistance\": 2, \"phantomMaxDistance\": 3}");
		assertEquals(1, close.phantomVanishDistance());
		assertEquals(2, close.phantomMinDistance());
		assertEquals(3, close.phantomMaxDistance());
	}

	@Test
	void sanitizedResetsSanityScaleWhenTiersAreOutOfOrder() {
		for (String bad : List.of("{\"tier2Below\": 80}", "{\"tier3Below\": 40}", "{\"tier1Below\": 100}",
				"{\"sanityMax\": 50}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
	}

	@Test
	void sanitizedResetsScreechTimesWhenOutOfOrder() {
		for (String bad : List.of("{\"screecherFirstScreechSeconds\": 80}", "{\"screecherSecondScreechSeconds\": 151}",
				"{\"screecherArrivalSeconds\": 60}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		HorrorConfig together = sanitizedWith("{\"screecherFirstScreechSeconds\": 10, "
				+ "\"screecherSecondScreechSeconds\": 10, \"screecherArrivalSeconds\": 10}");
		assertEquals(10, together.screecherArrivalSeconds());
	}

	@Test
	void sanitizedResetsNightLimitsWhenTheFloorIsAboveTheMinimum() {
		for (String bad : List.of("{\"screecherMinNightsFloor\": 9}",
				"{\"screecherMinNights\": 2, \"screecherMaxNights\": 12}",
				"{\"screecherMinNightsFloor\": 10, \"screecherMinNights\": 20, \"screecherMaxNights\": 12}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		assertEquals(8, sanitizedWith("{\"screecherMinNightsFloor\": 8}").screecherMinNightsFloor());
	}

	@Test
	void sanitizedResetsSpawnDistanceWhenTheSearchWouldReachTheTarget() {
		for (String bad : List.of("{\"screecherSpawnSearchRadius\": 48}", "{\"screecherSpawnDistance\": 16}",
				"{\"screecherSpawnSearchRadius\": -1}", "{\"screecherSpawnDistance\": 0}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		HorrorConfig exact = sanitizedWith("{\"screecherSpawnDistance\": 1, \"screecherSpawnSearchRadius\": 0}");
		assertEquals(1, exact.screecherSpawnDistance());
		assertEquals(0, exact.screecherSpawnSearchRadius());
	}

	@Test
	void sanitizedResetsSinewRangeWhenUnusable() {
		for (String bad : List.of("{\"screecherSinewMin\": 3}", "{\"screecherSinewMax\": 0}",
				"{\"screecherSinewMin\": -1}", "{\"screecherSinewMax\": 65}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		HorrorConfig none = sanitizedWith("{\"screecherSinewMin\": 0, \"screecherSinewMax\": 0}");
		assertEquals(0, none.screecherSinewMin());
		assertEquals(0, none.screecherSinewMax());
	}

	@Test
	void stageThresholdsCannotBeChanged() {
		assertThrows(UnsupportedOperationException.class,
				() -> HorrorConfig.defaults().stageThresholds().add(1));
	}
}
