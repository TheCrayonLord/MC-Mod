package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
		assertEquals(List.of(5, 10, 20, 35, 50, 75), c.nights().stageThresholds());
		assertEquals(0.25, c.nights().undergroundWeight());
		assertEquals(0.25, c.nights().otherDimensionWeight());
		assertEquals(128, c.nights().groupRadius());
		assertEquals(32, c.nights().omenRadius());
		assertEquals(0.25, c.nights().otherDimensionNightRate());
		assertEquals(100, c.sanity().sanityMax());
		assertEquals(70, c.sanity().tier1Below());
		assertEquals(40, c.sanity().tier2Below());
		assertEquals(20, c.sanity().tier3Below());
		assertEquals(1.5, c.sanity().drainNightOutdoors());
		assertEquals(1.0, c.sanity().drainDarkUnderground());
		assertEquals(6.0, c.sanity().drainSeeingHorror());
		assertEquals(0.6, c.sanity().restoreDaylight());
		assertEquals(0.5, c.sanity().restoreFirelight());
		assertEquals(35, c.sanity().restoreSleep());
		assertEquals(7, c.sanity().darkLightLevel());
		assertEquals(12, c.sanity().fireLightLevel());
		assertEquals(60, c.falseSenses().falseSoundMinSeconds());
		assertEquals(180, c.falseSenses().falseSoundMaxSeconds());
		assertEquals(8, c.falseSenses().falseSoundDistance());
		assertEquals(240, c.falseSenses().falseScreechMinSeconds());
		assertEquals(600, c.falseSenses().falseScreechMaxSeconds());
		assertEquals(48, c.falseSenses().falseScreechDistance());
		assertEquals(180, c.falseSenses().phantomMinSeconds());
		assertEquals(480, c.falseSenses().phantomMaxSeconds());
		assertEquals(16, c.falseSenses().phantomMinDistance());
		assertEquals(32, c.falseSenses().phantomMaxDistance());
		assertEquals(6, c.falseSenses().phantomVanishDistance());
		assertEquals(2, c.falseSenses().phantomStareSeconds());
		assertEquals(400, c.falseSenses().phantomLifetimeTicks());
		assertEquals(1, c.screecher().firstVisitMinNights());
		assertEquals(3, c.screecher().firstVisitMaxNights());
		assertEquals(8, c.screecher().minNights());
		assertEquals(15, c.screecher().maxNights());
		assertEquals(0.5, c.screecher().dodgedFactor());
		assertEquals(3, c.screecher().minNightsFloor());
		assertEquals(0, c.screecher().firstScreechSeconds());
		assertEquals(75, c.screecher().secondScreechSeconds());
		assertEquals(150, c.screecher().arrivalSeconds());
		assertEquals(48, c.screecher().spawnDistance());
		assertEquals(16, c.screecher().spawnSearchRadius());
		assertEquals(5, c.screecher().spawnRetries());
		assertEquals(2, c.screecher().spawnRetrySeconds());
		assertEquals(64, c.screecher().sleepBlockRadius());
		assertEquals(150, c.screecher().driveOffDamage());
		assertEquals(0.5, c.screecher().adaptResist());
		assertEquals(5, c.screecher().maxAdaptations());
		assertEquals(0.05, c.screecher().speedPerReturn());
		assertEquals(0.3, c.screecher().maxSpeedBonus());
		assertEquals(48, c.screecher().sightRange());
		assertEquals(4.5, c.screecher().reach());
		assertEquals(9.0, c.screecher().attackDamage());
		assertEquals(0.5, c.screecher().armourPiercingShare());
		assertEquals(5, c.screecher().shieldDisableSeconds());
		assertEquals(1.0, c.screecher().attackSeconds());
		assertEquals(0.36, c.screecher().baseSpeed());
		assertEquals(10, c.screecher().leaveSeconds());
		assertEquals(1, c.screecher().sinewMin());
		assertEquals(2, c.screecher().sinewMax());
		assertEquals(0.25, c.screecher().fireFactor());
		assertEquals(1, c.screecher().lowestGap());
		assertEquals(0.45, c.screecher().crawlSpeed());
		assertEquals(0.2, c.screecher().climbSpeed());
		assertEquals(64, c.screecher().climbHeight());
		assertFalse(c.screecher().shunsFire());
		assertEquals(96, c.screecher().longWay());
		assertEquals(20, c.stranger().minMinutes());
		assertEquals(45, c.stranger().maxMinutes());
		assertEquals(30, c.stranger().retrySeconds());
		assertEquals(24, c.stranger().minDistance());
		assertEquals(48, c.stranger().maxDistance());
		assertEquals(18, c.stranger().slipDistance());
		assertEquals(8, c.stranger().vanishDistance());
		assertEquals(30, c.stranger().slipTicks());
		assertEquals(90, c.stranger().lifetimeSeconds());
		assertEquals(70, c.stranger().viewAngle());
		assertEquals(24, c.stranger().searchTries());
		assertEquals(2, c.stranger().lowSanityTier());
		assertEquals(1200, c.stranger().duskTicks());
		assertEquals(48, c.stranger().villageDistance());
		assertEquals(0.5, c.stranger().windowChance());
		assertEquals(10, c.stranger().windowReach());
		assertEquals(3, c.stranger().windowVanishDistance());
		assertEquals(40, c.stranger().windowLifetimeSeconds());
		assertEquals(15, c.stranger().seenAngle());
		assertEquals(0.25, c.stranger().leaveChance());
		assertEquals(12, c.stranger().waterDistance());
		assertEquals(3, c.gaunt().fromStage());
		assertEquals(240, c.gaunt().minSeconds());
		assertEquals(600, c.gaunt().maxSeconds());
		assertEquals(5, c.gaunt().pairFromStage());
		assertEquals(2, c.gaunt().maxNearPlayer());
		assertEquals(48, c.gaunt().spawnDistance());
		assertEquals(24, c.gaunt().spawnHeight());
		assertEquals(30.0, c.gaunt().health());
		assertEquals(0.5, c.gaunt().flySpeed());
		assertEquals(0.9, c.gaunt().carrySpeed());
		assertEquals(1.5, c.gaunt().grabReach());
		assertEquals(18, c.gaunt().carryHeight());
		assertEquals(120, c.gaunt().carryMinDistance());
		assertEquals(220, c.gaunt().carryMaxDistance());
		assertEquals(3, c.gaunt().carryTurnBackFactor());
		assertEquals(9, c.gaunt().dropHeight());
		assertEquals(10.0, c.gaunt().releaseDamage());
		assertEquals(30, c.gaunt().patienceSeconds());
		assertEquals(0, c.gaunt().hideMin());
		assertEquals(2, c.gaunt().hideMax());
		assertEquals(12, c.gaunt().lanternRadius());
		assertEquals(8, c.gaunt().approachHeight());
		assertEquals(16, c.gaunt().swoopDistance());
		assertEquals(12, c.gaunt().circleHeight());
		assertEquals(10, c.gaunt().circleRadius());
		assertEquals(64, c.gaunt().leaveDistance());
		assertEquals(10, c.gaunt().leaveSeconds());
		assertEquals(96, c.gaunt().capRadius());
		assertEquals(8, c.gaunt().landingSearch());
		assertEquals(30, c.gaunt().graceSeconds());
		assertEquals(2, c.deepOne().fromStage());
		assertEquals(4, c.deepOne().raidFromStage());
		assertEquals(300, c.deepOne().minSeconds());
		assertEquals(900, c.deepOne().maxSeconds());
		assertEquals(3, c.deepOne().groupMin());
		assertEquals(4, c.deepOne().groupMax());
		assertEquals(6, c.deepOne().raidMin());
		assertEquals(8, c.deepOne().raidMax());
		assertEquals(12, c.deepOne().maxNearPlayer());
		assertEquals(64, c.deepOne().capRadius());
		assertEquals(20, c.deepOne().shoreDistance());
		assertEquals(20, c.deepOne().spawnMinDistance());
		assertEquals(40, c.deepOne().spawnMaxDistance());
		assertEquals(200, c.deepOne().minWaterSize());
		assertEquals(5, c.deepOne().minWaterWidth());
		assertEquals(24, c.deepOne().landRange());
		assertEquals(24.0, c.deepOne().health());
		assertEquals(5.0, c.deepOne().damage());
		assertEquals(0.23, c.deepOne().landSpeed());
		assertEquals(1.6, c.deepOne().swimSpeed());
		assertEquals(32, c.deepOne().followRange());
		assertEquals(0.5, c.deepOne().pull());
		assertEquals(4, c.deepOne().airDrainSeconds());
		assertEquals(0, c.deepOne().scaleMin());
		assertEquals(2, c.deepOne().scaleMax());
		assertEquals(0.05, c.deepOne().idolChance());
		assertEquals(1, c.deepOne().grudgePerKill());
		assertEquals(4, c.deepOne().grudgeMax());
		assertEquals(0.15, c.deepOne().grudgeHaste());
		assertEquals(16, c.deepOne().horrorDistance());
		assertEquals(30, c.deepOne().patienceSeconds());
		assertEquals(10, c.deepOne().retrySeconds());
		assertEquals(240, c.kraken().minSeconds());
		assertEquals(900, c.kraken().maxSeconds());
		assertEquals(20, c.kraken().minDepth());
		assertEquals(8, c.kraken().stirSeconds());
		assertEquals(0.4, c.kraken().slowFactor());
		assertEquals(4, c.kraken().tentacles());
		assertEquals(4.0, c.kraken().ringRadius());
		assertEquals(2, c.kraken().riseSeconds());
		assertEquals(3, c.kraken().gripSeconds());
		assertEquals(6.0, c.kraken().reach());
		assertEquals(16.0, c.kraken().tentacleHealth());
		assertEquals(14, c.kraken().crushSeconds());
		assertEquals(24, c.kraken().escapeDistance());
		assertEquals(900, c.kraken().graceSeconds());
		assertEquals(8, c.kraken().shadowDepth());
		assertEquals(0, c.kraken().tendonMin());
		assertEquals(1, c.kraken().tendonMax());
		assertEquals(24, c.kraken().horrorDistance());
		assertEquals(64, c.kraken().separation());
		assertEquals(10, c.kraken().loseSeconds());
		assertEquals(20, c.kraken().swimMinSeconds());
		assertEquals(60, c.kraken().swimMaxSeconds());
		assertEquals(0.25, c.kraken().pullSpeed());
		assertEquals(14, c.kraken().beakDepth());
		assertEquals(1.5, c.kraken().biteReach());
		assertEquals(1.0, c.kraken().biteSeconds());
		assertEquals(6.0, c.kraken().biteDamage());
		assertEquals(28.0, c.kraken().swimTentacleHealth());
		assertEquals(0.1, c.kraken().deepSwimRate());
		assertEquals(24, c.kraken().silhouetteDepth());
		assertEquals(3.0, c.kraken().woundHealDays());
		assertEquals(0.5, c.kraken().woundKeepShare());
		assertEquals(6, c.wardingFloat().radius());
		assertEquals(20, c.wardingFloat().minutes());
		assertEquals(430, c.krakenFight().health());
		assertEquals(0.15, c.krakenFight().guardedFactor());
		assertEquals(20, c.krakenFight().exposedSeconds());
		assertEquals(2, c.krakenFight().inkMin());
		assertEquals(4, c.krakenFight().inkMax());
		assertEquals(4, c.krakenFight().killTendonMin());
		assertEquals(8, c.krakenFight().killTendonMax());
		assertEquals(100, c.krakenFight().killExperience());
		assertEquals(64, c.krakenFight().killRadius());
		assertEquals(5, c.krakenFight().killQuietDays());
	}

	@Test
	void defaultsSurviveSanitizing() {
		assertEquals(HorrorConfig.defaults(), HorrorConfig.defaults().sanitized());
	}

	@Test
	void sanitizedKeepsGoodValues() {
		HorrorConfig c = sanitizedWith("{\"groupRadius\": 64, \"restoreSleep\": 0, \"stageThresholds\": [1,2,3,4,5,6]}");
		assertEquals(64, c.nights().groupRadius());
		assertEquals(0, c.sanity().restoreSleep());
		assertEquals(List.of(1, 2, 3, 4, 5, 6), c.nights().stageThresholds());
	}

	@Test
	void sanitizedReplacesBadValues() {
		assertEquals(128, sanitizedWith("{\"groupRadius\": -5}").nights().groupRadius());
		assertEquals(32, sanitizedWith("{\"omenRadius\": 0}").nights().omenRadius());
		assertEquals(100, sanitizedWith("{\"sanityMax\": 0}").sanity().sanityMax());
		assertEquals(1.5, sanitizedWith("{\"drainNightOutdoors\": -1}").sanity().drainNightOutdoors());
		assertEquals(7, sanitizedWith("{\"darkLightLevel\": 16}").sanity().darkLightLevel());
		assertEquals(60, sanitizedWith("{\"falseSoundMinSeconds\": 0}").falseSenses().falseSoundMinSeconds());
		assertEquals(8, sanitizedWith("{\"falseSoundDistance\": 0}").falseSenses().falseSoundDistance());
		assertEquals(600, sanitizedWith("{\"falseScreechMaxSeconds\": -1}").falseSenses().falseScreechMaxSeconds());
		assertEquals(48, sanitizedWith("{\"falseScreechDistance\": -48}").falseSenses().falseScreechDistance());
		assertEquals(2, sanitizedWith("{\"phantomStareSeconds\": 0}").falseSenses().phantomStareSeconds());
		assertEquals(400, sanitizedWith("{\"phantomLifetimeTicks\": -1}").falseSenses().phantomLifetimeTicks());
		assertEquals(0.5, sanitizedWith("{\"screecherAdaptResist\": 1.5}").screecher().adaptResist());
		assertEquals(0.5, sanitizedWith("{\"screecherDodgedFactor\": 0}").screecher().dodgedFactor());
		assertEquals(150, sanitizedWith("{\"screecherDriveOffDamage\": 1e999}").screecher().driveOffDamage());
		assertEquals(5, sanitizedWith("{\"screecherSpawnRetries\": -1}").screecher().spawnRetries());
		assertEquals(2, sanitizedWith("{\"screecherSpawnRetrySeconds\": 0}").screecher().spawnRetrySeconds());
		assertEquals(4.5, sanitizedWith("{\"screecherReach\": 0}").screecher().reach());
		assertEquals(4.5, sanitizedWith("{\"screecherReach\": 16.5}").screecher().reach());
		assertEquals(16, sanitizedWith("{\"screecherReach\": 16}").screecher().reach());
		assertEquals(9.0, sanitizedWith("{\"screecherAttackDamage\": -1}").screecher().attackDamage());
		assertEquals(0.5, sanitizedWith("{\"screecherArmourPiercingShare\": 1.1}").screecher().armourPiercingShare());
		assertEquals(0.5, sanitizedWith("{\"screecherArmourPiercingShare\": -0.1}").screecher().armourPiercingShare());
		assertEquals(0, sanitizedWith("{\"screecherArmourPiercingShare\": 0}").screecher().armourPiercingShare());
		assertEquals(1, sanitizedWith("{\"screecherArmourPiercingShare\": 1}").screecher().armourPiercingShare());
		assertEquals(5, sanitizedWith("{\"screecherShieldDisableSeconds\": -1}").screecher().shieldDisableSeconds());
		assertEquals(0, sanitizedWith("{\"screecherShieldDisableSeconds\": 0}").screecher().shieldDisableSeconds());
		assertEquals(1.0, sanitizedWith("{\"screecherAttackSeconds\": 0}").screecher().attackSeconds());
		assertEquals(0.36, sanitizedWith("{\"screecherBaseSpeed\": 1e999}").screecher().baseSpeed());
		assertEquals(10, sanitizedWith("{\"screecherLeaveSeconds\": 0}").screecher().leaveSeconds());
		assertEquals(5, sanitizedWith("{\"screecherMaxAdaptations\": -1}").screecher().maxAdaptations());
		assertEquals(5, sanitizedWith("{\"screecherMaxAdaptations\": 33}").screecher().maxAdaptations());
		assertEquals(0, sanitizedWith("{\"screecherMaxAdaptations\": 0}").screecher().maxAdaptations());
		assertEquals(32, sanitizedWith("{\"screecherMaxAdaptations\": 32}").screecher().maxAdaptations());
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
			"strangerSeenAngle, 90", "strangerWaterDistance, 48",
			"gauntFromStage, 7", "gauntMaxSeconds, 7200", "gauntPairFromStage, 8",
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
				"krakenWoundHealDays, 100", "krakenWoundKeepShare, 1",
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
		List<Integer> defaults = HorrorConfig.defaults().nights().stageThresholds();
		for (String bad : List.of("[5,10,10,35,50,75]", "[10,5,20,35,50,75]", "[0,10,20,35,50,75]",
				"[5,10,20]", "[5,null,20,35,50,75]", "null")) {
			assertEquals(defaults, sanitizedWith("{\"stageThresholds\": " + bad + "}").nights().stageThresholds(), bad);
		}
	}

	@Test
	void sanitizedResetsBothNightLimitsWhenCrossed() {
		HorrorConfig c = sanitizedWith("{\"screecherMinNights\": 20, \"screecherMaxNights\": 12, \"groupRadius\": 64}");
		assertEquals(8, c.screecher().minNights());
		assertEquals(15, c.screecher().maxNights());
		assertEquals(64, c.nights().groupRadius());
	}

	@Test
	void sharesOfTheFireAndOfTheNightElsewhereAreFromZeroToOne() {
		for (String bad : List.of("-0.1", "1.1", "1e999")) {
			assertEquals(0.25, sanitizedWith("{\"screecherFireFactor\": " + bad + "}").screecher().fireFactor(), bad);
			assertEquals(0.25, sanitizedWith("{\"otherDimensionNightRate\": " + bad + "}").nights()
					.otherDimensionNightRate(), bad);
		}
		for (double good : List.of(0.0, 1.0)) {
			assertEquals(good, sanitizedWith("{\"screecherFireFactor\": " + good + "}").screecher().fireFactor());
			assertEquals(good, sanitizedWith("{\"otherDimensionNightRate\": " + good + "}").nights()
					.otherDimensionNightRate());
		}
	}

	@Test
	void sanitizedResetsFirstVisitNightsWhenCrossed() {
		for (String bad : List.of("{\"screecherFirstVisitMinNights\": 4}", "{\"screecherFirstVisitMinNights\": 0}",
				"{\"screecherFirstVisitMaxNights\": 0}",
				"{\"screecherFirstVisitMinNights\": 6, \"screecherFirstVisitMaxNights\": 5}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		HorrorConfig late = sanitizedWith("{\"screecherFirstVisitMinNights\": 20, \"screecherFirstVisitMaxNights\": 20}");
		assertEquals(20, late.screecher().firstVisitMinNights());
		assertEquals(20, late.screecher().firstVisitMaxNights());
	}

	@Test
	void sanitizedResetsFalseSoundTimesWhenCrossed() {
		for (String bad : List.of("{\"falseSoundMinSeconds\": 181}", "{\"falseSoundMaxSeconds\": 59}",
				"{\"falseScreechMinSeconds\": 601}", "{\"falseScreechMaxSeconds\": 239}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		HorrorConfig together = sanitizedWith("{\"falseSoundMinSeconds\": 90, \"falseSoundMaxSeconds\": 90}");
		assertEquals(90, together.falseSenses().falseSoundMinSeconds());
		assertEquals(90, together.falseSenses().falseSoundMaxSeconds());
	}

	@Test
	void sanitizedResetsPhantomTimesWhenCrossed() {
		for (String bad : List.of("{\"phantomMinSeconds\": 481}", "{\"phantomMaxSeconds\": 179}",
				"{\"phantomMinSeconds\": 0}", "{\"phantomMaxSeconds\": -1}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		HorrorConfig together = sanitizedWith("{\"phantomMinSeconds\": 200, \"phantomMaxSeconds\": 200}");
		assertEquals(200, together.falseSenses().phantomMinSeconds());
		assertEquals(200, together.falseSenses().phantomMaxSeconds());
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
		assertEquals(1, close.falseSenses().phantomVanishDistance());
		assertEquals(2, close.falseSenses().phantomMinDistance());
		assertEquals(3, close.falseSenses().phantomMaxDistance());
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
		assertEquals(10, together.screecher().arrivalSeconds());
	}

	@Test
	void sanitizedResetsNightLimitsWhenTheFloorIsAboveTheMinimum() {
		for (String bad : List.of("{\"screecherMinNightsFloor\": 9}",
				"{\"screecherMinNights\": 2, \"screecherMaxNights\": 12}",
				"{\"screecherMinNightsFloor\": 10, \"screecherMinNights\": 20, \"screecherMaxNights\": 12}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		assertEquals(8, sanitizedWith("{\"screecherMinNightsFloor\": 8}").screecher().minNightsFloor());
	}

	@Test
	void sanitizedResetsSpawnDistanceWhenTheSearchWouldReachTheTarget() {
		for (String bad : List.of("{\"screecherSpawnSearchRadius\": 48}", "{\"screecherSpawnDistance\": 16}",
				"{\"screecherSpawnSearchRadius\": -1}", "{\"screecherSpawnDistance\": 0}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		HorrorConfig exact = sanitizedWith("{\"screecherSpawnDistance\": 1, \"screecherSpawnSearchRadius\": 0}");
		assertEquals(1, exact.screecher().spawnDistance());
		assertEquals(0, exact.screecher().spawnSearchRadius());
	}

	@Test
	void sanitizedResetsSinewRangeWhenUnusable() {
		for (String bad : List.of("{\"screecherSinewMin\": 3}", "{\"screecherSinewMax\": 0}",
				"{\"screecherSinewMin\": -1}", "{\"screecherSinewMax\": 65}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		HorrorConfig none = sanitizedWith("{\"screecherSinewMin\": 0, \"screecherSinewMax\": 0}");
		assertEquals(0, none.screecher().sinewMin());
		assertEquals(0, none.screecher().sinewMax());
	}

	@ParameterizedTest
	@CsvSource({
			"strangerMinMinutes, 1", "strangerMaxMinutes, 1", "strangerRetrySeconds, 5", "strangerMinDistance, 8",
			"strangerMaxDistance, 10", "strangerSlipDistance, 4", "strangerSlipTicks, 5",
			"strangerLifetimeSeconds, 5", "strangerViewAngle, 10", "strangerSearchTries, 1",
			"strangerLowSanityTier, 1", "strangerVillageDistance, 8", "strangerWindowChance, 0",
			"strangerWindowReach, 3", "strangerWindowVanishDistance, 1", "strangerWindowLifetimeSeconds, 5",
			"strangerLeaveChance, 0", "strangerDuskTicks, 0", "strangerVanishDistance, 1",
			"strangerSeenAngle, 1", "strangerWaterDistance, 1"})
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
				.stranger().minMinutes());
		assertEquals(HorrorConfig.defaults(),
				sanitizedWith("{\"strangerMinMinutes\": 601, \"strangerMaxMinutes\": 601}"));
		assertEquals(96, sanitizedWith("{\"strangerMinDistance\": 96, \"strangerMaxDistance\": 98}")
				.stranger().minDistance());
		assertEquals(24, sanitizedWith("{\"strangerMinDistance\": 97, \"strangerMaxDistance\": 128}")
				.stranger().minDistance());
		assertEquals(24, sanitizedWith("{\"strangerSlipDistance\": 24}").stranger().slipDistance());
		assertEquals(18, sanitizedWith("{\"strangerVanishDistance\": 18}").stranger().vanishDistance());
		assertEquals(10, sanitizedWith("{\"strangerWindowVanishDistance\": 10}").stranger().windowVanishDistance());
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
		assertEquals(24, narrow.stranger().minDistance());
		assertEquals(26, narrow.stranger().maxDistance());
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
		assertEquals(7200, sanitizedWith("{\"gauntMinSeconds\": 7200, \"gauntMaxSeconds\": 7200}").gaunt().minSeconds());
		assertEquals(HorrorConfig.defaults(),
				sanitizedWith("{\"gauntMinSeconds\": 7201, \"gauntMaxSeconds\": 7201}"));
		assertEquals(1000, sanitizedWith("{\"gauntCarryMinDistance\": 1000, \"gauntCarryMaxDistance\": 1000}")
				.gaunt().carryMinDistance());
		assertEquals(HorrorConfig.defaults(),
				sanitizedWith("{\"gauntCarryMinDistance\": 1001, \"gauntCarryMaxDistance\": 1001}"));
		assertEquals(64, sanitizedWith("{\"gauntHideMin\": 64, \"gauntHideMax\": 64}").gaunt().hideMin());
		assertEquals(HorrorConfig.defaults(), sanitizedWith("{\"gauntHideMin\": 65, \"gauntHideMax\": 65}"));
		assertEquals(19, sanitizedWith("{\"gauntDropHeight\": 19, \"gauntCarryHeight\": 20}").gaunt().dropHeight());
		HorrorConfig tooHigh = sanitizedWith("{\"gauntDropHeight\": 20, \"gauntCarryHeight\": 20}");
		assertEquals(9, tooHigh.gaunt().dropHeight());
		assertEquals(20, tooHigh.gaunt().carryHeight());
	}

	@Test
	void sanitizedResetsGauntPairsWhenCrossed() {
		for (String bad : List.of("{\"gauntMinSeconds\": 601}", "{\"gauntMaxSeconds\": 239}",
				"{\"gauntCarryMinDistance\": 221}", "{\"gauntCarryMaxDistance\": 119}", "{\"gauntHideMin\": 3}",
				"{\"gauntDropHeight\": 18}", "{\"gauntCarryHeight\": 9}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		HorrorConfig close = sanitizedWith("{\"gauntDropHeight\": 5, \"gauntCarryHeight\": 6}");
		assertEquals(5, close.gaunt().dropHeight());
		assertEquals(6, close.gaunt().carryHeight());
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
				.deepOne().minSeconds());
		assertEquals(HorrorConfig.defaults(),
				sanitizedWith("{\"deepOneMinSeconds\": 7201, \"deepOneMaxSeconds\": 7201}"));
		assertEquals(12, sanitizedWith("{\"deepOneGroupMin\": 12, \"deepOneGroupMax\": 12}").deepOne().groupMin());
		assertEquals(HorrorConfig.defaults(), sanitizedWith("{\"deepOneGroupMin\": 13, \"deepOneGroupMax\": 13}"));
		assertEquals(16, sanitizedWith("{\"deepOneRaidMin\": 16, \"deepOneRaidMax\": 16}").deepOne().raidMin());
		assertEquals(HorrorConfig.defaults(), sanitizedWith("{\"deepOneRaidMin\": 17, \"deepOneRaidMax\": 17}"));
		assertEquals(64, sanitizedWith("{\"deepOneSpawnMinDistance\": 64, \"deepOneSpawnMaxDistance\": 68, "
				+ "\"deepOneCapRadius\": 68}")
				.deepOne().spawnMinDistance());
		assertEquals(20, sanitizedWith("{\"deepOneSpawnMinDistance\": 65, \"deepOneSpawnMaxDistance\": 96, "
				+ "\"deepOneCapRadius\": 96}").deepOne().spawnMinDistance());
		assertEquals(96, sanitizedWith("{\"deepOneSpawnMaxDistance\": 96, \"deepOneCapRadius\": 96}")
				.deepOne().spawnMaxDistance());
		assertEquals(40, sanitizedWith("{\"deepOneSpawnMaxDistance\": 97, \"deepOneCapRadius\": 97}")
				.deepOne().spawnMaxDistance());
		assertEquals(96, sanitizedWith("{\"deepOneShoreDistance\": 96, \"deepOneLandRange\": 96}")
				.deepOne().shoreDistance());
		assertEquals(20, sanitizedWith("{\"deepOneShoreDistance\": 97, \"deepOneLandRange\": 96}")
				.deepOne().shoreDistance());
		assertEquals(8, sanitizedWith("{\"deepOneScaleMin\": 8, \"deepOneScaleMax\": 8}").deepOne().scaleMin());
		assertEquals(HorrorConfig.defaults(), sanitizedWith("{\"deepOneScaleMin\": 9, \"deepOneScaleMax\": 9}"));
		// The share of the wait is the only limit that is not a whole number.
		assertEquals(0.2, sanitizedWith("{\"deepOneGrudgeHaste\": 0.2}").deepOne().grudgeHaste());
		assertEquals(0.15, sanitizedWith("{\"deepOneGrudgeHaste\": 0.21}").deepOne().grudgeHaste());
	}

	/** Or those that have just come out would not count towards how many there can be. */
	@Test
	void sanitizedKeepsTheDeepOneCapRadiusFromFallingShortOfWhereTheyComeOut() {
		for (String bad : List.of("{\"deepOneCapRadius\": 39}", "{\"deepOneSpawnMaxDistance\": 65}",
				"{\"deepOneCapRadius\": 50, \"deepOneSpawnMinDistance\": 30, \"deepOneSpawnMaxDistance\": 51}")) {
			assertEquals(HorrorConfig.defaults(), sanitizedWith(bad), bad);
		}
		assertEquals(40, sanitizedWith("{\"deepOneCapRadius\": 40}").deepOne().capRadius());
		assertEquals(64, sanitizedWith("{\"deepOneSpawnMaxDistance\": 64}").deepOne().spawnMaxDistance());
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
		assertEquals(36, close.deepOne().spawnMinDistance());
		assertEquals(40, close.deepOne().spawnMaxDistance());
		assertEquals(4, close.deepOne().groupMin());
		assertEquals(8, close.deepOne().raidMin());
		// Just as far inland as the farthest player who is raided.
		assertEquals(24, sanitizedWith("{\"deepOneShoreDistance\": 24}").deepOne().shoreDistance());
		assertEquals(20, sanitizedWith("{\"deepOneLandRange\": 20}").deepOne().landRange());
	}

	@Test
	void stageThresholdsCannotBeChanged() {
		assertThrows(UnsupportedOperationException.class,
				() -> HorrorConfig.defaults().nights().stageThresholds().add(1));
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
			"krakenWoundHealDays, 0, -0.1", "krakenWoundKeepShare, 0, -0.1",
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
				.kraken().minSeconds());
		assertEquals(HorrorConfig.defaults(),
				sanitizedWith("{\"krakenMinSeconds\": 7201, \"krakenMaxSeconds\": 7201}"));
		assertEquals(600, sanitizedWith("{\"krakenSwimMinSeconds\": 600, \"krakenSwimMaxSeconds\": 600}")
				.kraken().swimMinSeconds());
		assertEquals(HorrorConfig.defaults(),
				sanitizedWith("{\"krakenSwimMinSeconds\": 601, \"krakenSwimMaxSeconds\": 601}"));
		// Farther out, those in the back seat of a boat could not strike every tentacle.
		assertEquals(4.25, sanitizedWith("{\"krakenRingRadius\": 4.25}").kraken().ringRadius());
		assertEquals(4, sanitizedWith("{\"krakenRingRadius\": 4.26}").kraken().ringRadius());
		assertEquals(16, sanitizedWith("{\"krakenReach\": 16}").kraken().reach());
		assertEquals(6, sanitizedWith("{\"krakenReach\": 16.1}").kraken().reach());
		assertEquals(4, sanitizedWith("{\"krakenTendonMin\": 4, \"krakenTendonMax\": 4}").kraken().tendonMin());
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
		assertEquals(5, close.kraken().reach());
		assertEquals(7, close.kraken().escapeDistance());
		assertEquals(1, close.kraken().tendonMin());
	}

	@Test
	void theScreechersWaysOfMovingAreLimited() {
		for (int gap : new int[] {1, 2, 5}) {
			assertEquals(gap, sanitizedWith("{\"screecherLowestGap\": " + gap + "}").screecher().lowestGap());
		}
		for (int gap : new int[] {0, 6, -1}) {
			assertEquals(1, sanitizedWith("{\"screecherLowestGap\": " + gap + "}").screecher().lowestGap(), "gap " + gap);
		}
		for (double speed : new double[] {0.1, 1}) {
			assertEquals(speed, sanitizedWith("{\"screecherCrawlSpeed\": " + speed + "}").screecher().crawlSpeed());
		}
		for (String speed : List.of("0.09", "1.1", "-1", "1e999")) {
			assertEquals(0.45, sanitizedWith("{\"screecherCrawlSpeed\": " + speed + "}").screecher().crawlSpeed(), speed);
			assertEquals(0.2, sanitizedWith("{\"screecherClimbSpeed\": " + speed.replace("0.09", "0.04") + "}")
					.screecher().climbSpeed(), speed);
		}
		for (double speed : new double[] {0.05, 1}) {
			assertEquals(speed, sanitizedWith("{\"screecherClimbSpeed\": " + speed + "}").screecher().climbSpeed());
		}
		for (int height : new int[] {0, 384}) {
			assertEquals(height, sanitizedWith("{\"screecherClimbHeight\": " + height + "}").screecher().climbHeight());
		}
		for (int height : new int[] {-1, 385}) {
			assertEquals(64, sanitizedWith("{\"screecherClimbHeight\": " + height + "}").screecher().climbHeight());
		}
		assertTrue(sanitizedWith("{\"screecherShunsFire\": true}").screecher().shunsFire());
		assertEquals(48, sanitizedWith("{\"screecherLongWay\": 48}").screecher().longWay());
		assertEquals(192, sanitizedWith("{\"screecherLongWay\": 192}").screecher().longWay());
		assertEquals(96, sanitizedWith("{\"screecherLongWay\": 47}").screecher().longWay());
		assertEquals(96, sanitizedWith("{\"screecherLongWay\": 193}").screecher().longWay());
	}
}
