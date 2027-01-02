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
		assertEquals(20, c.strangerMinMinutes());
		assertEquals(45, c.strangerMaxMinutes());
		assertEquals(30, c.strangerRetrySeconds());
		assertEquals(24, c.strangerMinDistance());
		assertEquals(48, c.strangerMaxDistance());
		assertEquals(18, c.strangerSlipDistance());
		assertEquals(8, c.strangerVanishDistance());
		assertEquals(30, c.strangerSlipTicks());
		assertEquals(90, c.strangerLifetimeSeconds());
		assertEquals(70, c.strangerViewAngle());
		assertEquals(24, c.strangerSearchTries());
		assertEquals(2, c.strangerLowSanityTier());
		assertEquals(1200, c.strangerDuskTicks());
		assertEquals(48, c.strangerVillageDistance());
		assertEquals(0.5, c.strangerWindowChance());
		assertEquals(10, c.strangerWindowReach());
		assertEquals(3, c.strangerWindowVanishDistance());
		assertEquals(40, c.strangerWindowLifetimeSeconds());
		assertEquals(15, c.strangerSeenAngle());
		assertEquals(0.25, c.strangerLeaveChance());
		assertEquals(3, c.gauntFromStage());
		assertEquals(240, c.gauntMinSeconds());
		assertEquals(600, c.gauntMaxSeconds());
		assertEquals(5, c.gauntPairFromStage());
		assertEquals(2, c.gauntMaxNearPlayer());
		assertEquals(48, c.gauntSpawnDistance());
		assertEquals(24, c.gauntSpawnHeight());
		assertEquals(30.0, c.gauntHealth());
		assertEquals(0.5, c.gauntFlySpeed());
		assertEquals(0.9, c.gauntCarrySpeed());
		assertEquals(1.5, c.gauntGrabReach());
		assertEquals(18, c.gauntCarryHeight());
		assertEquals(120, c.gauntCarryMinDistance());
		assertEquals(220, c.gauntCarryMaxDistance());
		assertEquals(3, c.gauntCarryTurnBackFactor());
		assertEquals(9, c.gauntDropHeight());
		assertEquals(10.0, c.gauntReleaseDamage());
		assertEquals(30, c.gauntPatienceSeconds());
		assertEquals(0, c.gauntHideMin());
		assertEquals(2, c.gauntHideMax());
		assertEquals(12, c.gauntLanternRadius());
		assertEquals(8, c.gauntApproachHeight());
		assertEquals(16, c.gauntSwoopDistance());
		assertEquals(12, c.gauntCircleHeight());
		assertEquals(10, c.gauntCircleRadius());
		assertEquals(64, c.gauntLeaveDistance());
		assertEquals(10, c.gauntLeaveSeconds());
		assertEquals(96, c.gauntCapRadius());
		assertEquals(8, c.gauntLandingSearch());
		assertEquals(30, c.gauntGraceSeconds());
		assertEquals(2, c.deepOneFromStage());
		assertEquals(4, c.deepOneRaidFromStage());
		assertEquals(300, c.deepOneMinSeconds());
		assertEquals(900, c.deepOneMaxSeconds());
		assertEquals(3, c.deepOneGroupMin());
		assertEquals(4, c.deepOneGroupMax());
		assertEquals(6, c.deepOneRaidMin());
		assertEquals(8, c.deepOneRaidMax());
		assertEquals(12, c.deepOneMaxNearPlayer());
		assertEquals(64, c.deepOneCapRadius());
		assertEquals(20, c.deepOneShoreDistance());
		assertEquals(20, c.deepOneSpawnMinDistance());
		assertEquals(40, c.deepOneSpawnMaxDistance());
		assertEquals(200, c.deepOneMinWaterSize());
		assertEquals(5, c.deepOneMinWaterWidth());
		assertEquals(24, c.deepOneLandRange());
		assertEquals(24.0, c.deepOneHealth());
		assertEquals(5.0, c.deepOneDamage());
		assertEquals(0.23, c.deepOneLandSpeed());
		assertEquals(1.6, c.deepOneSwimSpeed());
		assertEquals(32, c.deepOneFollowRange());
		assertEquals(0.5, c.deepOnePull());
		assertEquals(4, c.deepOneAirDrainSeconds());
		assertEquals(0, c.deepOneScaleMin());
		assertEquals(2, c.deepOneScaleMax());
		assertEquals(0.05, c.deepOneIdolChance());
		assertEquals(1, c.deepOneGrudgePerKill());
		assertEquals(4, c.deepOneGrudgeMax());
		assertEquals(0.15, c.deepOneGrudgeHaste());
		assertEquals(16, c.deepOneHorrorDistance());
		assertEquals(30, c.deepOnePatienceSeconds());
		assertEquals(10, c.deepOneRetrySeconds());
		assertEquals(240, c.krakenMinSeconds());
		assertEquals(900, c.krakenMaxSeconds());
		assertEquals(20, c.krakenMinDepth());
		assertEquals(8, c.krakenStirSeconds());
		assertEquals(0.4, c.krakenSlowFactor());
		assertEquals(4, c.krakenTentacles());
		assertEquals(4.0, c.krakenRingRadius());
		assertEquals(2, c.krakenRiseSeconds());
		assertEquals(3, c.krakenGripSeconds());
		assertEquals(6.0, c.krakenReach());
		assertEquals(16.0, c.krakenTentacleHealth());
		assertEquals(14, c.krakenCrushSeconds());
		assertEquals(24, c.krakenEscapeDistance());
		assertEquals(900, c.krakenGraceSeconds());
		assertEquals(8, c.krakenShadowDepth());
		assertEquals(0, c.krakenTendonMin());
		assertEquals(1, c.krakenTendonMax());
		assertEquals(24, c.krakenHorrorDistance());
		assertEquals(64, c.krakenSeparation());
		assertEquals(10, c.krakenLoseSeconds());
		assertEquals(20, c.krakenSwimMinSeconds());
		assertEquals(60, c.krakenSwimMaxSeconds());
		assertEquals(0.25, c.krakenPullSpeed());
		assertEquals(14, c.krakenBeakDepth());
		assertEquals(1.5, c.krakenBiteReach());
		assertEquals(1.0, c.krakenBiteSeconds());
		assertEquals(6.0, c.krakenBiteDamage());
		assertEquals(28.0, c.krakenSwimTentacleHealth());
		assertEquals(0.1, c.krakenDeepSwimRate());
		assertEquals(24, c.krakenSilhouetteDepth());
		assertEquals(6, c.wardingFloatRadius());
		assertEquals(20, c.wardingFloatMinutes());
		assertEquals(430, c.krakenHealth());
		assertEquals(0.15, c.krakenGuardedFactor());
		assertEquals(20, c.krakenExposedSeconds());
		assertEquals(2, c.krakenInkMin());
		assertEquals(4, c.krakenInkMax());
		assertEquals(4, c.krakenKillTendonMin());
		assertEquals(8, c.krakenKillTendonMax());
		assertEquals(100, c.krakenKillExperience());
		assertEquals(64, c.krakenKillRadius());
		assertEquals(5, c.krakenKillQuietDays());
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
			"screecherLeaveSeconds, 86400", "strangerMaxMinutes, 600", "strangerRetrySeconds, 600",
			"strangerMaxDistance, 128", "strangerSlipTicks, 200", "strangerLifetimeSeconds, 600",
			"strangerViewAngle, 180", "strangerSearchTries, 200", "strangerLowSanityTier, 3",
			"strangerVillageDistance, 128", "strangerWindowChance, 1", "strangerWindowReach, 32",
			"strangerWindowLifetimeSeconds, 600", "strangerLeaveChance, 1", "strangerDuskTicks, 6000",
			"strangerSeenAngle, 90", "gauntFromStage, 7", "gauntMaxSeconds, 7200", "gauntPairFromStage, 8",
			"gauntMaxNearPlayer, 8", "gauntSpawnDistance, 96", "gauntSpawnHeight, 64", "gauntHealth, 1024",
			"gauntFlySpeed, 3", "gauntCarrySpeed, 3", "gauntGrabReach, 6", "gauntCarryHeight, 20",
			"gauntCarryMaxDistance, 1000", "gauntCarryTurnBackFactor, 10", "gauntReleaseDamage, 1024",
			"gauntPatienceSeconds, 600",
			"gauntHideMax, 64", "gauntLanternRadius, 48",
			"gauntApproachHeight, 64", "gauntSwoopDistance, 64", "gauntCircleHeight, 64", "gauntCircleRadius, 48",
			"gauntLeaveDistance, 256", "gauntLeaveSeconds, 120", "gauntCapRadius, 256", "gauntLandingSearch, 32",
				"gauntGraceSeconds, 3600",
				"deepOneFromStage, 7", "deepOneRaidFromStage, 8", "deepOneMaxSeconds, 7200", "deepOneGroupMax, 12",
				"deepOneRaidMax, 16", "deepOneMaxNearPlayer, 32", "deepOneCapRadius, 256",
				"deepOneMinWaterSize, 1024", "deepOneMinWaterWidth, 16", "deepOneLandRange, 96", "deepOneHealth, 1024",
				"deepOneDamage, 100", "deepOneLandSpeed, 1", "deepOneSwimSpeed, 5", "deepOneFollowRange, 96",
				"deepOnePull, 2", "deepOneAirDrainSeconds, 15", "deepOneScaleMax, 8", "deepOneIdolChance, 1",
				"deepOneGrudgePerKill, 8", "deepOneGrudgeMax, 16", "deepOneHorrorDistance, 64",
				"deepOnePatienceSeconds, 600", "deepOneRetrySeconds, 600",
				"krakenMaxSeconds, 7200", "krakenMinDepth, 64", "krakenStirSeconds, 60", "krakenSlowFactor, 1",
				"krakenTentacles, 8", "krakenRiseSeconds, 20", "krakenGripSeconds, 30", "krakenTentacleHealth, 1024",
				"krakenCrushSeconds, 120", "krakenEscapeDistance, 96", "krakenGraceSeconds, 7200",
				"krakenShadowDepth, 32", "krakenTendonMax, 4", "krakenHorrorDistance, 64",
				"krakenSeparation, 256", "krakenLoseSeconds, 120", "krakenSwimMaxSeconds, 600", "krakenPullSpeed, 1",
				"krakenBeakDepth, 48", "krakenBiteReach, 4", "krakenBiteSeconds, 10", "krakenBiteDamage, 40",
				"krakenSwimTentacleHealth, 200", "krakenDeepSwimRate, 1", "krakenSilhouetteDepth, 128",
				"wardingFloatRadius, 32", "wardingFloatMinutes, 600", "krakenHealth, 5000", "krakenGuardedFactor, 1",
				"krakenExposedSeconds, 120", "krakenInkMax, 64", "krakenKillTendonMax, 64", "krakenKillExperience, 10000",
				"krakenKillRadius, 512", "krakenKillQuietDays, 100"})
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

	@ParameterizedTest
	@CsvSource({
			"strangerMinMinutes, 1", "strangerMaxMinutes, 1", "strangerRetrySeconds, 5", "strangerMinDistance, 8",
			"strangerMaxDistance, 10", "strangerSlipDistance, 4", "strangerSlipTicks, 5",
			"strangerLifetimeSeconds, 5", "strangerViewAngle, 10", "strangerSearchTries, 1",
			"strangerLowSanityTier, 1", "strangerVillageDistance, 8", "strangerWindowChance, 0",
			"strangerWindowReach, 3", "strangerWindowVanishDistance, 1", "strangerWindowLifetimeSeconds, 5",
			"strangerLeaveChance, 0", "strangerDuskTicks, 0", "strangerVanishDistance, 1",
			"strangerSeenAngle, 1"})
	void sanitizedReplacesStrangerValuesBelowTheirLimit(String field, int limit) {
		// The other halves of the pairs are moved out of the way, so that only this field's limit is at work.
		String others = "{\"strangerMinMinutes\": 1, \"strangerMinDistance\": 8, \"strangerMaxDistance\": 48, "
				+ "\"strangerSlipDistance\": 4, \"strangerVanishDistance\": 1, \"strangerWindowVanishDistance\": 1}";
		JsonObject json = GSON.fromJson(others, JsonObject.class);
		json.addProperty(field, limit);
		assertEquals(limit, GSON.toJsonTree(sanitizedWith(json.toString())).getAsJsonObject().get(field).getAsInt());
		json.addProperty(field, limit - 1);
		JsonObject below = GSON.toJsonTree(sanitizedWith(json.toString())).getAsJsonObject();
		assertEquals(GSON.toJsonTree(HorrorConfig.defaults()).getAsJsonObject().get(field), below.get(field));
	}

	/** These may not be above the other half of their pair either, so that has to be raised to test their limit. */
	@Test
	void sanitizedLimitsTheStrangersSmallerValues() {
		assertEquals(600, sanitizedWith("{\"strangerMinMinutes\": 600, \"strangerMaxMinutes\": 600}")
				.strangerMinMinutes());
		assertEquals(HorrorConfig.defaults(),
				sanitizedWith("{\"strangerMinMinutes\": 601, \"strangerMaxMinutes\": 601}"));
		assertEquals(96, sanitizedWith("{\"strangerMinDistance\": 96, \"strangerMaxDistance\": 98}")
				.strangerMinDistance());
		assertEquals(24, sanitizedWith("{\"strangerMinDistance\": 97, \"strangerMaxDistance\": 128}")
				.strangerMinDistance());
		assertEquals(24, sanitizedWith("{\"strangerSlipDistance\": 24}").strangerSlipDistance());
		assertEquals(18, sanitizedWith("{\"strangerVanishDistance\": 18}").strangerVanishDistance());
		assertEquals(10, sanitizedWith("{\"strangerWindowVanishDistance\": 10}").strangerWindowVanishDistance());
	}

	@Test
	void sanitizedResetsStrangerPairsWhenCrossed() {
		for (String bad : List.of("{\"strangerMaxMinutes\": 19}", "{\"strangerMinMinutes\": 46}",
				"{\"strangerMaxDistance\": 23}", "{\"strangerMaxDistance\": 24}", "{\"strangerMaxDistance\": 25}",
				"{\"strangerMinDistance\": 49}", "{\"strangerSlipDistance\": 25}",
				"{\"strangerWindowVanishDistance\": 11}", "{\"strangerWindowReach\": 4, \"strangerWindowVanishDistance\": 5}",
				"{\"strangerVanishDistance\": 19}", "{\"strangerSlipDistance\": 7}",
				// Resetting only the crossed two would leave the nearest distance above the farthest.
				"{\"strangerMinDistance\": 8, \"strangerMaxDistance\": 10, \"strangerSlipDistance\": 9}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		// With less than two blocks between them there is no room for a place to stand.
		HorrorConfig narrow = sanitizedWith("{\"strangerMaxDistance\": 26}");
		assertEquals(24, narrow.strangerMinDistance());
		assertEquals(26, narrow.strangerMaxDistance());
	}

	@ParameterizedTest
	@CsvSource({
			"gauntFromStage, 1, 0", "gauntMinSeconds, 10, 9", "gauntMaxSeconds, 10, 9", "gauntPairFromStage, 1, 0",
			"gauntMaxNearPlayer, 1, 0", "gauntSpawnDistance, 16, 15", "gauntSpawnHeight, 8, 7", "gauntHealth, 1, 0.9",
			"gauntFlySpeed, 0.05, 0.04", "gauntCarrySpeed, 0.05, 0.04", "gauntGrabReach, 0.5, 0.4",
			"gauntCarryHeight, 6, 5", "gauntCarryMinDistance, 8, 7", "gauntCarryMaxDistance, 8, 7",
			"gauntCarryTurnBackFactor, 2, 1", "gauntDropHeight, 0, -1", "gauntReleaseDamage, 1, 0.9",
			"gauntPatienceSeconds, 1, 0",
			"gauntHideMin, 0, -1", "gauntHideMax, 0, -1",
			"gauntLanternRadius, 1, 0",
			"gauntApproachHeight, 2, 1", "gauntSwoopDistance, 4, 3", "gauntCircleHeight, 4, 3",
			"gauntCircleRadius, 2, 1", "gauntLeaveDistance, 16, 15", "gauntLeaveSeconds, 1, 0",
			"gauntCapRadius, 16, 15", "gauntLandingSearch, 1, 0", "gauntGraceSeconds, 0, -1"})
	void sanitizedReplacesGauntValuesBelowTheirLimit(String field, double limit, double below) {
		// The other halves of the pairs are moved out of the way, so that only this field's limit is at work.
		JsonObject json = GSON.fromJson(
				"{\"gauntMinSeconds\": 10, \"gauntCarryMinDistance\": 8, \"gauntDropHeight\": 0}", JsonObject.class);
		json.addProperty(field, limit);
		assertEquals(limit, GSON.toJsonTree(sanitizedWith(json.toString())).getAsJsonObject().get(field).getAsDouble());
		json.addProperty(field, below);
		JsonObject sanitized = GSON.toJsonTree(sanitizedWith(json.toString())).getAsJsonObject();
		assertEquals(GSON.toJsonTree(HorrorConfig.defaults()).getAsJsonObject().get(field), sanitized.get(field));
	}

	/** These may not be above the other half of their pair either, so that has to be raised to test their limit. */
	@Test
	void sanitizedLimitsTheGauntsSmallerValues() {
		assertEquals(7200, sanitizedWith("{\"gauntMinSeconds\": 7200, \"gauntMaxSeconds\": 7200}").gauntMinSeconds());
		assertEquals(HorrorConfig.defaults(),
				sanitizedWith("{\"gauntMinSeconds\": 7201, \"gauntMaxSeconds\": 7201}"));
		assertEquals(1000, sanitizedWith("{\"gauntCarryMinDistance\": 1000, \"gauntCarryMaxDistance\": 1000}")
				.gauntCarryMinDistance());
		assertEquals(HorrorConfig.defaults(),
				sanitizedWith("{\"gauntCarryMinDistance\": 1001, \"gauntCarryMaxDistance\": 1001}"));
		assertEquals(64, sanitizedWith("{\"gauntHideMin\": 64, \"gauntHideMax\": 64}").gauntHideMin());
		assertEquals(HorrorConfig.defaults(), sanitizedWith("{\"gauntHideMin\": 65, \"gauntHideMax\": 65}"));
		assertEquals(19, sanitizedWith("{\"gauntDropHeight\": 19, \"gauntCarryHeight\": 20}").gauntDropHeight());
		HorrorConfig tooHigh = sanitizedWith("{\"gauntDropHeight\": 20, \"gauntCarryHeight\": 20}");
		assertEquals(9, tooHigh.gauntDropHeight());
		assertEquals(20, tooHigh.gauntCarryHeight());
	}

	@Test
	void sanitizedResetsGauntPairsWhenCrossed() {
		for (String bad : List.of("{\"gauntMinSeconds\": 601}", "{\"gauntMaxSeconds\": 239}",
				"{\"gauntCarryMinDistance\": 221}", "{\"gauntCarryMaxDistance\": 119}", "{\"gauntHideMin\": 3}",
				"{\"gauntDropHeight\": 18}", "{\"gauntCarryHeight\": 9}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		HorrorConfig close = sanitizedWith("{\"gauntDropHeight\": 5, \"gauntCarryHeight\": 6}");
		assertEquals(5, close.gauntDropHeight());
		assertEquals(6, close.gauntCarryHeight());
	}

	@ParameterizedTest
	@CsvSource({
			"deepOneFromStage, 1, 0", "deepOneRaidFromStage, 1, 0", "deepOneMinSeconds, 10, 9",
			"deepOneMaxSeconds, 10, 9", "deepOneGroupMin, 1, 0", "deepOneGroupMax, 1, 0", "deepOneRaidMin, 1, 0",
			"deepOneRaidMax, 1, 0", "deepOneMaxNearPlayer, 1, 0", "deepOneCapRadius, 16, 15",
			"deepOneShoreDistance, 8, 7", "deepOneSpawnMinDistance, 8, 7", "deepOneSpawnMaxDistance, 12, 11",
			"deepOneMinWaterSize, 16, 15", "deepOneMinWaterWidth, 1, 0", "deepOneLandRange, 8, 7", "deepOneHealth, 1, 0.9", "deepOneDamage, 0, -0.1",
			"deepOneLandSpeed, 0.05, 0.04", "deepOneSwimSpeed, 0.1, 0.09", "deepOneFollowRange, 8, 7",
			"deepOnePull, 0, -0.1", "deepOneAirDrainSeconds, 0, -1", "deepOneScaleMin, 0, -1", "deepOneScaleMax, 0, -1",
			"deepOneIdolChance, 0, -0.1", "deepOneGrudgePerKill, 0, -1", "deepOneGrudgeMax, 0, -1",
			"deepOneGrudgeHaste, 0, -0.01", "deepOneHorrorDistance, 0, -1",
			"deepOnePatienceSeconds, 1, 0", "deepOneRetrySeconds, 1, 0"})
	void sanitizedReplacesDeepOneValuesBelowTheirLimit(String field, double limit, double below) {
		// The other halves of the pairs are moved out of the way, so that only this field's limit is at work.
		JsonObject json = GSON.fromJson("{\"deepOneMinSeconds\": 10, \"deepOneGroupMin\": 1, \"deepOneRaidMin\": 1, "
				+ "\"deepOneShoreDistance\": 8, \"deepOneSpawnMinDistance\": 8, \"deepOneScaleMin\": 0}", JsonObject.class);
		if (field.equals("deepOneCapRadius")) {
			json.addProperty("deepOneSpawnMaxDistance", 12);
		}
		json.addProperty(field, limit);
		assertEquals(limit, GSON.toJsonTree(sanitizedWith(json.toString())).getAsJsonObject().get(field).getAsDouble());
		json.addProperty(field, below);
		JsonObject sanitized = GSON.toJsonTree(sanitizedWith(json.toString())).getAsJsonObject();
		assertEquals(GSON.toJsonTree(HorrorConfig.defaults()).getAsJsonObject().get(field), sanitized.get(field));
	}

	/** These may not be above the other half of their pair either, so that has to be raised to test their limit. */
	@Test
	void sanitizedLimitsTheDeepOnesSmallerValues() {
		assertEquals(7200, sanitizedWith("{\"deepOneMinSeconds\": 7200, \"deepOneMaxSeconds\": 7200}")
				.deepOneMinSeconds());
		assertEquals(HorrorConfig.defaults(),
				sanitizedWith("{\"deepOneMinSeconds\": 7201, \"deepOneMaxSeconds\": 7201}"));
		assertEquals(12, sanitizedWith("{\"deepOneGroupMin\": 12, \"deepOneGroupMax\": 12}").deepOneGroupMin());
		assertEquals(HorrorConfig.defaults(), sanitizedWith("{\"deepOneGroupMin\": 13, \"deepOneGroupMax\": 13}"));
		assertEquals(16, sanitizedWith("{\"deepOneRaidMin\": 16, \"deepOneRaidMax\": 16}").deepOneRaidMin());
		assertEquals(HorrorConfig.defaults(), sanitizedWith("{\"deepOneRaidMin\": 17, \"deepOneRaidMax\": 17}"));
		assertEquals(64, sanitizedWith("{\"deepOneSpawnMinDistance\": 64, \"deepOneSpawnMaxDistance\": 68, "
				+ "\"deepOneCapRadius\": 68}")
				.deepOneSpawnMinDistance());
		assertEquals(20, sanitizedWith("{\"deepOneSpawnMinDistance\": 65, \"deepOneSpawnMaxDistance\": 96, "
				+ "\"deepOneCapRadius\": 96}").deepOneSpawnMinDistance());
		assertEquals(96, sanitizedWith("{\"deepOneSpawnMaxDistance\": 96, \"deepOneCapRadius\": 96}")
				.deepOneSpawnMaxDistance());
		assertEquals(40, sanitizedWith("{\"deepOneSpawnMaxDistance\": 97, \"deepOneCapRadius\": 97}")
				.deepOneSpawnMaxDistance());
		assertEquals(96, sanitizedWith("{\"deepOneShoreDistance\": 96, \"deepOneLandRange\": 96}")
				.deepOneShoreDistance());
		assertEquals(20, sanitizedWith("{\"deepOneShoreDistance\": 97, \"deepOneLandRange\": 96}")
				.deepOneShoreDistance());
		assertEquals(8, sanitizedWith("{\"deepOneScaleMin\": 8, \"deepOneScaleMax\": 8}").deepOneScaleMin());
		assertEquals(HorrorConfig.defaults(), sanitizedWith("{\"deepOneScaleMin\": 9, \"deepOneScaleMax\": 9}"));
		// The share of the wait is the only limit that is not a whole number.
		assertEquals(0.2, sanitizedWith("{\"deepOneGrudgeHaste\": 0.2}").deepOneGrudgeHaste());
		assertEquals(0.15, sanitizedWith("{\"deepOneGrudgeHaste\": 0.21}").deepOneGrudgeHaste());
	}

	/** Or those that have just come out would not count towards how many there can be. */
	@Test
	void sanitizedKeepsTheDeepOneCapRadiusFromFallingShortOfWhereTheyComeOut() {
		for (String bad : List.of("{\"deepOneCapRadius\": 39}", "{\"deepOneSpawnMaxDistance\": 65}",
				"{\"deepOneCapRadius\": 50, \"deepOneSpawnMinDistance\": 30, \"deepOneSpawnMaxDistance\": 51}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		assertEquals(40, sanitizedWith("{\"deepOneCapRadius\": 40}").deepOneCapRadius());
		assertEquals(64, sanitizedWith("{\"deepOneSpawnMaxDistance\": 64}").deepOneSpawnMaxDistance());
	}

	@Test
	void sanitizedResetsDeepOnePairsWhenCrossed() {
		for (String bad : List.of("{\"deepOneMinSeconds\": 901}", "{\"deepOneMaxSeconds\": 299}",
				"{\"deepOneGroupMin\": 5}", "{\"deepOneGroupMax\": 2}", "{\"deepOneRaidMin\": 9}",
				"{\"deepOneRaidMax\": 5}", "{\"deepOneSpawnMinDistance\": 37}", "{\"deepOneSpawnMaxDistance\": 23}",
				"{\"deepOneScaleMin\": 3}", "{\"deepOneShoreDistance\": 25}", "{\"deepOneLandRange\": 19}",
				"{\"deepOneShoreDistance\": 60, \"deepOneLandRange\": 59}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		HorrorConfig close = sanitizedWith("{\"deepOneSpawnMinDistance\": 36, \"deepOneSpawnMaxDistance\": 40, "
				+ "\"deepOneGroupMin\": 4, \"deepOneRaidMin\": 8}");
		assertEquals(36, close.deepOneSpawnMinDistance());
		assertEquals(40, close.deepOneSpawnMaxDistance());
		assertEquals(4, close.deepOneGroupMin());
		assertEquals(8, close.deepOneRaidMin());
		// Just as far inland as the farthest player who is raided.
		assertEquals(24, sanitizedWith("{\"deepOneShoreDistance\": 24}").deepOneShoreDistance());
		assertEquals(20, sanitizedWith("{\"deepOneLandRange\": 20}").deepOneLandRange());
	}

	@Test
	void stageThresholdsCannotBeChanged() {
		assertThrows(UnsupportedOperationException.class,
				() -> HorrorConfig.defaults().stageThresholds().add(1));
	}

	@ParameterizedTest
	@CsvSource({
			"krakenMinSeconds, 10, 9", "krakenMaxSeconds, 10, 9", "krakenMinDepth, 6, 5", "krakenStirSeconds, 1, 0",
			"krakenSlowFactor, 0.05, 0.04", "krakenTentacles, 1, 0", "krakenRingRadius, 2, 1.9",
			"krakenRiseSeconds, 1, 0", "krakenGripSeconds, 1, 0", "krakenReach, 4, 1.9", "krakenTentacleHealth, 1, 0.9",
			"krakenCrushSeconds, 1, 0", "krakenEscapeDistance, 8, 3", "krakenGraceSeconds, 0, -1",
			"krakenShadowDepth, 3, 2", "krakenTendonMin, 0, -1", "krakenTendonMax, 0, -1",
			"krakenHorrorDistance, 0, -1", "krakenSeparation, 16, 15", "krakenLoseSeconds, 1, 0",
			"krakenSwimMinSeconds, 5, 4", "krakenSwimMaxSeconds, 5, 4", "krakenPullSpeed, 0.05, 0.04",
			"krakenBeakDepth, 4, 3", "krakenBiteReach, 0.5, 0.4", "krakenBiteSeconds, 0.25, 0.2", "krakenBiteDamage, 1, 0.9",
			"krakenSwimTentacleHealth, 1, 0.9", "krakenDeepSwimRate, 0, -0.1", "krakenSilhouetteDepth, 2, 1",
			"wardingFloatRadius, 1, 0", "wardingFloatMinutes, 1, 0", "krakenHealth, 20, 19", "krakenGuardedFactor, 0, -0.1",
			"krakenExposedSeconds, 0, -1", "krakenInkMin, 0, -1", "krakenInkMax, 2, -1", "krakenKillTendonMin, 0, -1",
			"krakenKillTendonMax, 4, -1", "krakenKillExperience, 0, -1", "krakenKillRadius, 8, 7",
			"krakenKillQuietDays, 0, -1"})
	void sanitizedReplacesKrakenValuesBelowTheirLimit(String field, double limit, double below) {
		// The other half of the pair is moved out of the way, so that only this field's limit is at work.
		JsonObject json = GSON.fromJson("{\"krakenMinSeconds\": 10, \"krakenSwimMinSeconds\": 5}", JsonObject.class);
		json.addProperty(field, limit);
		assertEquals(limit, GSON.toJsonTree(sanitizedWith(json.toString())).getAsJsonObject().get(field).getAsDouble());
		json.addProperty(field, below);
		JsonObject sanitized = GSON.toJsonTree(sanitizedWith(json.toString())).getAsJsonObject();
		assertEquals(GSON.toJsonTree(HorrorConfig.defaults()).getAsJsonObject().get(field), sanitized.get(field));
	}

	/** These may not be above the other half of their pair either, so that has to be raised to test their limit. */
	@Test
	void sanitizedLimitsTheKrakensSmallerValues() {
		assertEquals(7200, sanitizedWith("{\"krakenMinSeconds\": 7200, \"krakenMaxSeconds\": 7200}")
				.krakenMinSeconds());
		assertEquals(HorrorConfig.defaults(),
				sanitizedWith("{\"krakenMinSeconds\": 7201, \"krakenMaxSeconds\": 7201}"));
		assertEquals(600, sanitizedWith("{\"krakenSwimMinSeconds\": 600, \"krakenSwimMaxSeconds\": 600}")
				.krakenSwimMinSeconds());
		assertEquals(HorrorConfig.defaults(),
				sanitizedWith("{\"krakenSwimMinSeconds\": 601, \"krakenSwimMaxSeconds\": 601}"));
		// Farther out, those in the back seat of a boat could not strike every tentacle.
		assertEquals(4.25, sanitizedWith("{\"krakenRingRadius\": 4.25}").krakenRingRadius());
		assertEquals(4, sanitizedWith("{\"krakenRingRadius\": 4.26}").krakenRingRadius());
		assertEquals(16, sanitizedWith("{\"krakenReach\": 16}").krakenReach());
		assertEquals(6, sanitizedWith("{\"krakenReach\": 16.1}").krakenReach());
		assertEquals(4, sanitizedWith("{\"krakenTendonMin\": 4, \"krakenTendonMax\": 4}").krakenTendonMin());
		assertEquals(HorrorConfig.defaults(), sanitizedWith("{\"krakenTendonMin\": 5, \"krakenTendonMax\": 5}"));
		for (String pair : List.of("krakenInk", "krakenKillTendon")) {
			String both = "{\"" + pair + "Min\": %1$s, \"" + pair + "Max\": %1$s}";
			assertEquals(64, GSON.toJsonTree(sanitizedWith(both.formatted(64))).getAsJsonObject().get(pair + "Min").getAsInt());
			assertEquals(HorrorConfig.defaults(), sanitizedWith(both.formatted(65)), pair);
		}
	}

	/** A ring it cannot reach, or a boat that is away while still within reach, resets all three. */
	@Test
	void sanitizedResetsKrakenGroupsWhenCrossed() {
		for (String bad : List.of("{\"krakenMinSeconds\": 901}", "{\"krakenMaxSeconds\": 239}",
				"{\"krakenSwimMinSeconds\": 61}", "{\"krakenSwimMaxSeconds\": 19}",
				"{\"krakenTendonMin\": 2}", "{\"krakenInkMin\": 5}", "{\"krakenInkMax\": 1}",
				"{\"krakenKillTendonMin\": 9}", "{\"krakenKillTendonMax\": 3}", 
				"{\"krakenRingRadius\": 3, \"krakenReach\": 2.5}", "{\"krakenReach\": 3.9}", "{\"krakenEscapeDistance\": 7}",
				"{\"krakenReach\": 15, \"krakenEscapeDistance\": 16}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		HorrorConfig close = sanitizedWith("{\"krakenRingRadius\": 4.25, \"krakenReach\": 5, "
				+ "\"krakenEscapeDistance\": 7, \"krakenTendonMin\": 1}");
		assertEquals(5, close.krakenReach());
		assertEquals(7, close.krakenEscapeDistance());
		assertEquals(1, close.krakenTendonMin());
	}
}
