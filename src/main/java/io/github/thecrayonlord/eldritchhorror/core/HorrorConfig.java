package io.github.thecrayonlord.eldritchhorror.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Every tunable number in the mod. Drain and restore rates are sanity points per minute,
 * except {@code restoreSleep}, which is per sleep.
 */
public record HorrorConfig(
		/* Night counts at which stages 2 to 7 begin. */
		List<Integer> stageThresholds,
		double undergroundWeight,
		double otherDimensionWeight,
		int groupRadius,
		/* How far from the player, in blocks, an omen night reaches. */
		int omenRadius,
		double sanityMax,
		double tier1Below,
		double tier2Below,
		double tier3Below,
		double drainNightOutdoors,
		double drainDarkUnderground,
		double drainSeeingHorror,
		double restoreDaylight,
		double restoreFirelight,
		double restoreSleep,
		int darkLightLevel,
		int fireLightLevel,
		/* Time between small false sounds, and how far away, in blocks, they can seem to be. */
		int falseSoundMinSeconds,
		int falseSoundMaxSeconds,
		int falseSoundDistance,
		/* Time at night between false screeches, and how far away, in blocks, they seem to be. */
		int falseScreechMinSeconds,
		int falseScreechMaxSeconds,
		int falseScreechDistance,
		/* Time at night between phantoms: screechers that only one player sees, and that are not there. */
		int phantomMinSeconds,
		int phantomMaxSeconds,
		/* How far from the player, in blocks, a phantom appears, and how near they can come before it vanishes. */
		int phantomMinDistance,
		int phantomMaxDistance,
		int phantomVanishDistance,
		/* How long the player can look straight at a phantom, and how long one lasts if left alone. */
		int phantomStareSeconds,
		int phantomLifetimeTicks,
		/* Nights from the first on which someone can hear it to its first visit, which is best heard only. */
		int screecherFirstVisitMinNights,
		int screecherFirstVisitMaxNights,
		int screecherMinNights,
		int screecherMaxNights,
		double screecherDodgedFactor,
		int screecherMinNightsFloor,
		int screecherFirstScreechSeconds,
		int screecherSecondScreechSeconds,
		int screecherArrivalSeconds,
		int screecherSpawnDistance,
		/* How far from the ideal place, in blocks, to look for one where it can appear. */
		int screecherSpawnSearchRadius,
		/* How many more times to look if there is none, and the time between tries. */
		int screecherSpawnRetries,
		int screecherSpawnRetrySeconds,
		int screecherSleepBlockRadius,
		double screecherDriveOffDamage,
		double screecherAdaptResist,
		int screecherMaxAdaptations,
		double screecherSpeedPerReturn,
		double screecherMaxSpeedBonus,
		/* How far it can see and hear, and be seen, in blocks. */
		int screecherSightRange,
		/* How far it can strike, in blocks, and the time between strikes. */
		double screecherReach,
		double screecherAttackDamage,
		/* The share of each strike that armour and enchantments do nothing against, from 0 to 1. */
		double screecherArmourPiercingShare,
		/* How long a shield that stops a strike is out of use. */
		double screecherShieldDisableSeconds,
		double screecherAttackSeconds,
		double screecherBaseSpeed,
		/* The longest it stays in sight once it has begun to leave. */
		int screecherLeaveSeconds,
		/* How many strange sinews it drops when driven off. */
		int screecherSinewMin,
		int screecherSinewMax,
		/* Time between one player's sightings of the stranger, and before trying again where there was no place. */
		int strangerMinMinutes,
		int strangerMaxMinutes,
		int strangerRetrySeconds,
		/* How far from the player, in blocks, it appears behind cover. */
		int strangerMinDistance,
		int strangerMaxDistance,
		/* How near the player can come before it slips out of sight. */
		int strangerSlipDistance,
		/* How near the player can come before it is gone at once. */
		int strangerVanishDistance,
		/* How long the slip takes, and how long it stays if left alone. */
		int strangerSlipTicks,
		int strangerLifetimeSeconds,
		/* How many degrees to either side of where the player looks it can appear. */
		int strangerViewAngle,
		/* How many places to try before giving up. */
		int strangerSearchTries,
		/* The sanity tier from which it takes its tall pale form by day. */
		int strangerLowSanityTier,
		/* How long the start of the night counts as dusk, when it looks almost like a villager. */
		int strangerDuskTicks,
		/* How near a village, in blocks, a player sees it almost like a villager. */
		int strangerVillageDistance,
		/* The chance, from 0 to 1, that it comes to a window, and how far from the player the window may be. */
		double strangerWindowChance,
		int strangerWindowReach,
		/* How near the player can come before it leaves the window, and how long it waits there. */
		int strangerWindowVanishDistance,
		int strangerWindowLifetimeSeconds,
		/* How near to it, in degrees, the player must look to have seen it at the window. */
		int strangerSeenAngle,
		/* The chance, from 0 to 1, that it leaves something behind. */
		double strangerLeaveChance,
		/* The stage from which night-gaunts hunt, and the time between one player's visits from them. */
		int gauntFromStage,
		int gauntMinSeconds,
		int gauntMaxSeconds,
		/* The stage from which they come in pairs (8 is never), and how many can be near one player at once. */
		int gauntPairFromStage,
		int gauntMaxNearPlayer,
		/* How near one counts towards that, in blocks over the land. */
		int gauntCapRadius,
		/* How far off and how high above the player, in blocks, one appears. */
		int gauntSpawnDistance,
		int gauntSpawnHeight,
		double gauntHealth,
		/* How fast one flies alone, and with a player, in blocks per tick. */
		double gauntFlySpeed,
		double gauntCarrySpeed,
		/* How near it must be to take hold of a player, in blocks. */
		double gauntGrabReach,
		/* How high above the ground it keeps on its way, and how near the player it swoops. */
		int gauntApproachHeight,
		int gauntSwoopDistance,
		/* How high above a player whom it cannot take it circles, and how wide. */
		int gauntCircleHeight,
		int gauntCircleRadius,
		/* How high above the ground it carries, and how far from where it took them, in blocks. */
		int gauntCarryHeight,
		int gauntCarryMinDistance,
		int gauntCarryMaxDistance,
		/* With nowhere safe to let go by this many times the planned distance, it turns back to where it took them. */
		int gauntCarryTurnBackFactor,
		/* How high above the ground, in blocks, it lets go. */
		int gauntDropHeight,
		/* How much damage makes it let go early. */
		double gauntReleaseDamage,
		/* How long it hunts with nobody to take before it leaves. */
		int gauntPatienceSeconds,
		/* Once it leaves, it is gone when no player is this near, in blocks, or after this long. */
		int gauntLeaveDistance,
		int gauntLeaveSeconds,
		/* How long after one lets go of a player none may take them. */
		int gauntGraceSeconds,
		/* How many gaunt hides one drops. */
		int gauntHideMin,
		int gauntHideMax,
		/* How near a warding lantern, in blocks, they will not swoop. */
		int gauntLanternRadius,
		/* How far from where they hung, in blocks, a player who left the game in its grip may be set down. */
		int gauntLandingSearch,
		/* The stage from which Deep Ones raid, and from which they come in larger raids (8 is never). */
		int deepOneFromStage,
		int deepOneRaidFromStage,
		/* Time between raids on one player, counted only while a raid could come. */
		int deepOneMinSeconds,
		int deepOneMaxSeconds,
		/* How many come before the larger raids begin, and in a larger raid. */
		int deepOneGroupMin,
		int deepOneGroupMax,
		int deepOneRaidMin,
		int deepOneRaidMax,
		/* How many can be near one player at once, and how near one counts towards that, in blocks. That is no nearer than they come out. */
		int deepOneMaxNearPlayer,
		int deepOneCapRadius,
		/* How near suitable water a player must be to be raided, in blocks. No more than they go from it. */
		int deepOneShoreDistance,
		/* How far from the player, in blocks, one comes out of the water. */
		int deepOneSpawnMinDistance,
		int deepOneSpawnMaxDistance,
		/* How many blocks of surface a body of water needs to count as a coast or river. */
		int deepOneMinWaterSize,
		/* How wide the water must be, both ways, round the place where one comes up, in blocks. */
		int deepOneMinWaterWidth,
		/* How far from its water one goes, in blocks. */
		int deepOneLandRange,
		double deepOneHealth,
		double deepOneDamage,
		double deepOneLandSpeed,
		double deepOneSwimSpeed,
		int deepOneFollowRange,
		/* The speed a struck player is given toward the water, in blocks per tick, and the air one hit takes. */
		double deepOnePull,
		int deepOneAirDrainSeconds,
		/* How many deep scales one drops, and the chance, from 0 to 1, of a sea idol. */
		int deepOneScaleMin,
		int deepOneScaleMax,
		double deepOneIdolChance,
		/* What a kill adds to the killer's grudge, its limit, and the share of the wait each point removes. */
		int deepOneGrudgePerKill,
		int deepOneGrudgeMax,
		double deepOneGrudgeHaste,
		/* Within this many blocks and in view, one counts as seeing a horror. */
		int deepOneHorrorDistance,
		/* How long one that has nobody to hunt waits under water before it is gone. */
		int deepOnePatienceSeconds,
		/* How soon a raid that found no way ashore is tried again. */
		int deepOneRetrySeconds,
		/* Time afloat on deep water between one player's encounters with the kraken. */
		int krakenMinSeconds,
		int krakenMaxSeconds,
		/* How many blocks of water there must be under the boat. */
		int krakenMinDepth,
		/* How long the boat is only slowed while something passes under it, and the share of its speed it keeps. */
		int krakenStirSeconds,
		double krakenSlowFactor,
		/* How many tentacles rise, and how far from the boat, in blocks. Farther than usual, swords do not reach them. */
		int krakenTentacles,
		double krakenRingRadius,
		/* How long they take to rise, and how long a risen one takes to take hold. */
		int krakenRiseSeconds,
		int krakenGripSeconds,
		/* How far from its place one can take hold, in blocks. */
		double krakenReach,
		double krakenTentacleHealth,
		/* How long the boat bears being gripped, counted for each tentacle that grips, before it breaks.
		   As it is, an iron sword frees it if its bearer starts within four seconds. */
		int krakenCrushSeconds,
		/* How far off, in blocks, a boat that none holds has got away at once. */
		int krakenEscapeDistance,
		/* How long after an encounter the same player is left alone. */
		int krakenGraceSeconds,
		/* How far under the surface the shape passes, in blocks. */
		int krakenShadowDepth,
		/* How many tendons a cut tentacle drops. */
		int krakenTendonMin,
		int krakenTendonMax,
		/* Within this many blocks and in view, it counts as seeing a horror. */
		int krakenHorrorDistance,
		/* No encounter begins this near to another, in blocks. */
		int krakenSeparation,
		/* How long a boat must be out of reach of every tentacle to be rid of them, wherever it is. */
		int krakenLoseSeconds,
		/* Time swimming on deep water until the kraken comes for one player. Short, as a boat is the safe way across. */
		int krakenSwimMinSeconds,
		int krakenSwimMaxSeconds,
		/* How fast it pulls a swimmer to its beak, in blocks a tick. */
		double krakenPullSpeed,
		/* How far under the surface the beak is, in blocks. Less where the body would be in the sea bed. */
		int krakenBeakDepth,
		/* So near to the beak, in blocks, a swimmer is bitten. */
		double krakenBiteReach,
		double krakenBiteSeconds,
		double krakenBiteDamage,
		/* Health of a tentacle that holds a swimmer. One that holds a boat has krakenTentacleHealth. */
		double krakenSwimTentacleHealth,
		/* How fast the time until it comes runs for a swimmer far down, as a share of how fast it does at the surface. */
		double krakenDeepSwimRate,
		/* How far under the surface that is. Nearer to it, they stand out more against the sky. */
		int krakenSilhouetteDepth,
		/* How near to a boat with a warding float the kraken comes for nobody, in blocks, and how long one lasts at sea. */
		int wardingFloatRadius,
		int wardingFloatMinutes,
		/* Health of the kraken, which it has again in full each time it comes. Only its beak can be hurt. */
		int krakenHealth,
		/* The share of a blow on the beak that counts while it still has a tentacle that is not cut. */
		double krakenGuardedFactor,
		/* How long it lies there with its beak exposed once they are cut. With 0 it sinks away at once. */
		int krakenExposedSeconds,
		/* What it leaves when it is killed, besides its beak. */
		int krakenInkMin,
		int krakenInkMax,
		int krakenKillTendonMin,
		int krakenKillTendonMax,
		int krakenKillExperience,
		/* Those within this many blocks of it as it dies have killed it, and are left alone for so many days. */
		int krakenKillRadius,
		int krakenKillQuietDays) {

	private static final int STAGE_THRESHOLD_COUNT = 6;
	private static final int MAX_LIGHT_LEVEL = 15;
	private static final int MAX_STACK = 64;
	/* The screecher searches every block in reach for an opening, so the work grows with the cube of this. */
	private static final double MAX_REACH = 16;
	/* A real day. Counted in ticks, a time much longer than this would overflow. */
	private static final int MAX_SECONDS = 24 * 60 * 60;
	private static final int MAX_TICKS = MAX_SECONDS * 20;
	/* For distances that are only compared with others, or that sounds carry. */
	private static final int MAX_RADIUS = 1024;
	/* For distances over which it looks for a path or for animals, or has to be in land that is loaded. */
	private static final int MAX_RANGE = 128;
	/* Places for it to appear are looked for block by block, at any height if underground. */
	private static final int MAX_PHANTOM_DISTANCE = 64;
	private static final int MAX_SEARCH_RADIUS = 32;
	private static final int MAX_STRANGER_MINUTES = 600;
	/* For each of the stranger's times that is counted in seconds. */
	private static final int MAX_STRANGER_SECONDS = 600;
	private static final int MAX_STRANGER_MIN_DISTANCE = 96;
	/* It stands beyond its cover, which must be this much nearer than the farthest that it may be. */
	private static final int STRANGER_DISTANCE_SPREAD = 2;
	/* About half of the night. */
	private static final int MAX_DUSK_TICKS = 6000;
	private static final int MAX_SANITY_TIER = 3;
	private static final int MAX_STAGE = STAGE_THRESHOLD_COUNT + 1;
	private static final int MAX_GAUNT_SECONDS = 2 * 60 * 60;
	private static final double MIN_GAUNT_SPEED = 0.05;
	private static final double MAX_GAUNT_SPEED = 3;
	private static final int MAX_GAUNT_CARRY_DISTANCE = 1000;
	/*
	 * A fall takes a point of health for each block beyond the third. From no higher than these, with the little
	 * that a night-gaunt may overshoot, an unarmoured player at full health lives.
	 */
	private static final int MAX_GAUNT_CARRY_HEIGHT = 20;
	private static final int MAX_GAUNT_DROP_HEIGHT = 19;
	private static final int MAX_DEEP_ONE_SECONDS = 2 * 60 * 60;
	private static final int MAX_DEEP_ONE_SPAWN_DISTANCE = 96;
	/* The Deep Ones' farthest spawn distance is this much beyond the nearest, to leave room to come out. */
	private static final int DEEP_ONE_SPAWN_SPREAD = 4;
	/* With no more than this, the wait is not taken away altogether by the largest grudge there can be. */
	private static final double MAX_DEEP_ONE_GRUDGE_HASTE = 0.2;

	private static final int MAX_KRAKEN_SECONDS = 2 * 60 * 60;
	private static final int MAX_KRAKEN_SWIM_SECONDS = 600;
	static final int MIN_KRAKEN_BEAK_DEPTH = 4;
	/* A ring that is narrower than this would stand in the boat. */
	private static final double MIN_KRAKEN_RING_RADIUS = 2;
	/** From any farther, one in the back seat could not strike the tentacle that is the farthest from them. */
	private static final double MAX_KRAKEN_RING_RADIUS = 4.25;
	private static final double MAX_KRAKEN_REACH = 16;
	/* A boat has got away only once it is this much beyond the reach of a tentacle. */
	private static final int KRAKEN_ESCAPE_BEYOND_REACH = 2;
	/* What that comes to for the shortest reach there can be. */
	private static final int MIN_KRAKEN_ESCAPE_DISTANCE = (int) MIN_KRAKEN_RING_RADIUS + KRAKEN_ESCAPE_BEYOND_REACH;

	public HorrorConfig {
		if (stageThresholds != null) {
			stageThresholds = Collections.unmodifiableList(new ArrayList<>(stageThresholds));
		}
	}

	public static HorrorConfig defaults() {
		return new HorrorConfig(
				List.of(5, 10, 20, 35, 50, 75),
				0.25, 0.25, 128, 32,
				100, 70, 40, 20,
				1.5, 1.0, 6.0, 0.6, 0.5, 35,
				7, 12,
				60, 180, 8,
				240, 600, 48,
				180, 480, 16, 32, 6, 2, 400,
				1, 3, 8, 15, 0.5, 3,
				0, 75, 150,
				48, 16, 5, 2, 64,
				150, 0.5, 4, 0.05, 0.3,
				48,
				4.5, 9.0, 0.5, 5, 1.0, 0.36,
				10, 1, 2,
				20, 45, 30, 24, 48, 18, 8, 30, 90, 70, 24, 2, 1200, 48, 0.5, 10, 3, 40, 15, 0.25,
				3, 240, 600, 5, 2, 96, 48, 24, 30.0, 0.5, 0.9, 1.5, 8, 16, 12, 10, 18, 120, 220, 3, 9, 10.0, 30, 64, 10, 30,
				0, 2, 12, 8,
				2, 4, 300, 900, 3, 4, 6, 8, 12, 64, 20, 20, 40, 200, 5, 24, 24.0, 5.0, 0.23, 1.6, 32, 0.5, 4, 0, 2, 0.05,
				1, 4, 0.15, 16, 30, 10,
				240, 900, 20, 8, 0.4, 4, 4.0, 2, 3, 6.0, 16.0, 14, 24, 900, 8, 0, 1, 24, 64, 10,
				20, 60, 0.25, 14, 1.5, 1.0, 6.0, 28.0, 0.1, 24,
				6, 20, 430, 0.15, 20, 2, 4, 4, 8, 100, 64, 5);
	}

	/** The highest stage: one more than the number of thresholds, as the first stage needs none. */
	public int lastStage() {
		return stageThresholds.size() + 1;
	}

	/** This config with every unusable value replaced by its default. */
	public HorrorConfig sanitized() {
		HorrorConfig d = defaults();

		int firstVisitMin = positive(screecherFirstVisitMinNights, d.screecherFirstVisitMinNights);
		int firstVisitMax = positive(screecherFirstVisitMaxNights, d.screecherFirstVisitMaxNights);
		if (firstVisitMin > firstVisitMax) {
			firstVisitMin = d.screecherFirstVisitMinNights;
			firstVisitMax = d.screecherFirstVisitMaxNights;
		}
		int minNights = positive(screecherMinNights, d.screecherMinNights);
		int maxNights = positive(screecherMaxNights, d.screecherMaxNights);
		int floor = positive(screecherMinNightsFloor, d.screecherMinNightsFloor);
		if (minNights > maxNights) {
			minNights = d.screecherMinNights;
			maxNights = d.screecherMaxNights;
		}
		if (floor > minNights) {
			minNights = d.screecherMinNights;
			maxNights = d.screecherMaxNights;
			floor = d.screecherMinNightsFloor;
		}

		int firstScreech = notNegative(screecherFirstScreechSeconds, d.screecherFirstScreechSeconds);
		int secondScreech = notNegative(screecherSecondScreechSeconds, d.screecherSecondScreechSeconds);
		int arrival = notNegative(screecherArrivalSeconds, MAX_SECONDS, d.screecherArrivalSeconds);
		if (firstScreech > secondScreech || secondScreech > arrival) {
			firstScreech = d.screecherFirstScreechSeconds;
			secondScreech = d.screecherSecondScreechSeconds;
			arrival = d.screecherArrivalSeconds;
		}

		int soundMin = positive(falseSoundMinSeconds, d.falseSoundMinSeconds);
		int soundMax = positive(falseSoundMaxSeconds, MAX_SECONDS, d.falseSoundMaxSeconds);
		if (soundMin > soundMax) {
			soundMin = d.falseSoundMinSeconds;
			soundMax = d.falseSoundMaxSeconds;
		}
		int screechMin = positive(falseScreechMinSeconds, d.falseScreechMinSeconds);
		int screechMax = positive(falseScreechMaxSeconds, MAX_SECONDS, d.falseScreechMaxSeconds);
		if (screechMin > screechMax) {
			screechMin = d.falseScreechMinSeconds;
			screechMax = d.falseScreechMaxSeconds;
		}

		int phantomMin = positive(phantomMinSeconds, d.phantomMinSeconds);
		int phantomMax = positive(phantomMaxSeconds, MAX_SECONDS, d.phantomMaxSeconds);
		if (phantomMin > phantomMax) {
			phantomMin = d.phantomMinSeconds;
			phantomMax = d.phantomMaxSeconds;
		}
		int phantomNearest = positive(phantomMinDistance, d.phantomMinDistance);
		int phantomFarthest = positive(phantomMaxDistance, MAX_PHANTOM_DISTANCE, d.phantomMaxDistance);
		int phantomVanish = positive(phantomVanishDistance, d.phantomVanishDistance);
		if (phantomVanish >= phantomNearest || phantomNearest >= phantomFarthest) {
			// It would vanish as it appeared, or have nowhere to appear.
			phantomNearest = d.phantomMinDistance;
			phantomFarthest = d.phantomMaxDistance;
			phantomVanish = d.phantomVanishDistance;
		}

		int spawnDistance = positive(screecherSpawnDistance, MAX_RANGE, d.screecherSpawnDistance);
		int searchRadius = notNegative(screecherSpawnSearchRadius, MAX_SEARCH_RADIUS, d.screecherSpawnSearchRadius);
		if (searchRadius >= spawnDistance) {
			// It could appear on top of its target.
			spawnDistance = d.screecherSpawnDistance;
			searchRadius = d.screecherSpawnSearchRadius;
		}

		int sinewMin = notNegative(screecherSinewMin, d.screecherSinewMin);
		int sinewMax = notNegative(screecherSinewMax, d.screecherSinewMax);
		if (sinewMin > sinewMax || sinewMax > MAX_STACK) {
			sinewMin = d.screecherSinewMin;
			sinewMax = d.screecherSinewMax;
		}

		int strangerMin = between(strangerMinMinutes, 1, MAX_STRANGER_MINUTES, d.strangerMinMinutes);
		int strangerMax = between(strangerMaxMinutes, 1, MAX_STRANGER_MINUTES, d.strangerMaxMinutes);
		if (strangerMin > strangerMax) {
			strangerMin = d.strangerMinMinutes;
			strangerMax = d.strangerMaxMinutes;
		}
		int strangerNearest = between(strangerMinDistance, 8, MAX_STRANGER_MIN_DISTANCE, d.strangerMinDistance);
		int strangerFarthest = between(strangerMaxDistance, 8 + STRANGER_DISTANCE_SPREAD, MAX_RANGE, d.strangerMaxDistance);
		int strangerSlip = between(strangerSlipDistance, 4, MAX_STRANGER_MIN_DISTANCE, d.strangerSlipDistance);
		int strangerVanish = between(strangerVanishDistance, 1, MAX_STRANGER_MIN_DISTANCE, d.strangerVanishDistance);
		if (strangerVanish > strangerSlip || strangerSlip > strangerNearest
				|| strangerNearest + STRANGER_DISTANCE_SPREAD > strangerFarthest) {
			strangerNearest = d.strangerMinDistance;
			strangerFarthest = d.strangerMaxDistance;
			strangerSlip = d.strangerSlipDistance;
			strangerVanish = d.strangerVanishDistance;
		}
		int windowReach = between(strangerWindowReach, 3, MAX_SEARCH_RADIUS, d.strangerWindowReach);
		int windowVanish = between(strangerWindowVanishDistance, 1, MAX_SEARCH_RADIUS, d.strangerWindowVanishDistance);
		if (windowVanish > windowReach) {
			windowReach = d.strangerWindowReach;
			windowVanish = d.strangerWindowVanishDistance;
		}

		int gauntMin = between(gauntMinSeconds, 10, MAX_GAUNT_SECONDS, d.gauntMinSeconds);
		int gauntMax = between(gauntMaxSeconds, 10, MAX_GAUNT_SECONDS, d.gauntMaxSeconds);
		if (gauntMin > gauntMax) {
			gauntMin = d.gauntMinSeconds;
			gauntMax = d.gauntMaxSeconds;
		}
		int carryNearest = between(gauntCarryMinDistance, 8, MAX_GAUNT_CARRY_DISTANCE, d.gauntCarryMinDistance);
		int carryFarthest = between(gauntCarryMaxDistance, 8, MAX_GAUNT_CARRY_DISTANCE, d.gauntCarryMaxDistance);
		if (carryNearest > carryFarthest) {
			carryNearest = d.gauntCarryMinDistance;
			carryFarthest = d.gauntCarryMaxDistance;
		}
		int carryHeight = between(gauntCarryHeight, 6, MAX_GAUNT_CARRY_HEIGHT, d.gauntCarryHeight);
		int dropHeight = between(gauntDropHeight, 0, MAX_GAUNT_DROP_HEIGHT, d.gauntDropHeight);
		if (dropHeight >= carryHeight) {
			carryHeight = d.gauntCarryHeight;
			dropHeight = d.gauntDropHeight;
		}
		int hideMin = between(gauntHideMin, 0, MAX_STACK, d.gauntHideMin);
		int hideMax = between(gauntHideMax, 0, MAX_STACK, d.gauntHideMax);
		if (hideMin > hideMax) {
			hideMin = d.gauntHideMin;
			hideMax = d.gauntHideMax;
		}

		int deepMin = between(deepOneMinSeconds, 10, MAX_DEEP_ONE_SECONDS, d.deepOneMinSeconds);
		int deepMax = between(deepOneMaxSeconds, 10, MAX_DEEP_ONE_SECONDS, d.deepOneMaxSeconds);
		if (deepMin > deepMax) {
			deepMin = d.deepOneMinSeconds;
			deepMax = d.deepOneMaxSeconds;
		}
		int groupMin = between(deepOneGroupMin, 1, 12, d.deepOneGroupMin);
		int groupMax = between(deepOneGroupMax, 1, 12, d.deepOneGroupMax);
		if (groupMin > groupMax) {
			groupMin = d.deepOneGroupMin;
			groupMax = d.deepOneGroupMax;
		}
		int raidMin = between(deepOneRaidMin, 1, 16, d.deepOneRaidMin);
		int raidMax = between(deepOneRaidMax, 1, 16, d.deepOneRaidMax);
		if (raidMin > raidMax) {
			raidMin = d.deepOneRaidMin;
			raidMax = d.deepOneRaidMax;
		}
		int deepNearest = between(deepOneSpawnMinDistance, 8, 64, d.deepOneSpawnMinDistance);
		int deepFarthest = between(deepOneSpawnMaxDistance, 8 + DEEP_ONE_SPAWN_SPREAD, MAX_DEEP_ONE_SPAWN_DISTANCE,
				d.deepOneSpawnMaxDistance);
		if (deepNearest + DEEP_ONE_SPAWN_SPREAD > deepFarthest) {
			deepNearest = d.deepOneSpawnMinDistance;
			deepFarthest = d.deepOneSpawnMaxDistance;
		}
		int deepCapRadius = between(deepOneCapRadius, 16, 256, d.deepOneCapRadius);
		if (deepCapRadius < deepFarthest) {
			// Those that have just come out would not count towards how many there can be.
			deepCapRadius = d.deepOneCapRadius;
			deepNearest = d.deepOneSpawnMinDistance;
			deepFarthest = d.deepOneSpawnMaxDistance;
		}
		int shoreDistance = between(deepOneShoreDistance, 8, 96, d.deepOneShoreDistance);
		int landRange = between(deepOneLandRange, 8, 96, d.deepOneLandRange);
		if (shoreDistance > landRange) {
			// They would be sent after players whom they turn back before reaching.
			shoreDistance = d.deepOneShoreDistance;
			landRange = d.deepOneLandRange;
		}
		int scaleMin = between(deepOneScaleMin, 0, 8, d.deepOneScaleMin);
		int scaleMax = between(deepOneScaleMax, 0, 8, d.deepOneScaleMax);
		if (scaleMin > scaleMax) {
			scaleMin = d.deepOneScaleMin;
			scaleMax = d.deepOneScaleMax;
		}

		int krakenMin = between(krakenMinSeconds, 10, MAX_KRAKEN_SECONDS, d.krakenMinSeconds);
		int krakenMax = between(krakenMaxSeconds, 10, MAX_KRAKEN_SECONDS, d.krakenMaxSeconds);
		if (krakenMin > krakenMax) {
			krakenMin = d.krakenMinSeconds;
			krakenMax = d.krakenMaxSeconds;
		}
		int swimMin = between(krakenSwimMinSeconds, 5, MAX_KRAKEN_SWIM_SECONDS, d.krakenSwimMinSeconds);
		int swimMax = between(krakenSwimMaxSeconds, 5, MAX_KRAKEN_SWIM_SECONDS, d.krakenSwimMaxSeconds);
		if (swimMin > swimMax) {
			swimMin = d.krakenSwimMinSeconds;
			swimMax = d.krakenSwimMaxSeconds;
		}
		double ringRadius = between(krakenRingRadius, MIN_KRAKEN_RING_RADIUS, MAX_KRAKEN_RING_RADIUS, d.krakenRingRadius);
		double reach = between(krakenReach, MIN_KRAKEN_RING_RADIUS, MAX_KRAKEN_REACH, d.krakenReach);
		int escapeDistance = between(krakenEscapeDistance, MIN_KRAKEN_ESCAPE_DISTANCE, 96, d.krakenEscapeDistance);
		if (ringRadius > reach || reach + KRAKEN_ESCAPE_BEYOND_REACH > escapeDistance) {
			// None could grip from its place, or a boat would count as away while still within reach.
			ringRadius = d.krakenRingRadius;
			reach = d.krakenReach;
			escapeDistance = d.krakenEscapeDistance;
		}
		int tendonMin = between(krakenTendonMin, 0, 4, d.krakenTendonMin);
		int tendonMax = between(krakenTendonMax, 0, 4, d.krakenTendonMax);
		if (tendonMin > tendonMax) {
			tendonMin = d.krakenTendonMin;
			tendonMax = d.krakenTendonMax;
		}
		int inkMin = between(krakenInkMin, 0, MAX_STACK, d.krakenInkMin);
		int inkMax = between(krakenInkMax, 0, MAX_STACK, d.krakenInkMax);
		if (inkMin > inkMax) {
			inkMin = d.krakenInkMin;
			inkMax = d.krakenInkMax;
		}
		int killTendonMin = between(krakenKillTendonMin, 0, MAX_STACK, d.krakenKillTendonMin);
		int killTendonMax = between(krakenKillTendonMax, 0, MAX_STACK, d.krakenKillTendonMax);
		if (killTendonMin > killTendonMax) {
			killTendonMin = d.krakenKillTendonMin;
			killTendonMax = d.krakenKillTendonMax;
		}

		double max = positive(sanityMax, d.sanityMax);
		double tier1 = positive(tier1Below, d.tier1Below);
		double tier2 = positive(tier2Below, d.tier2Below);
		double tier3 = positive(tier3Below, d.tier3Below);
		boolean tiersOutOfOrder = !(max > tier1 && tier1 > tier2 && tier2 > tier3);

		return new HorrorConfig(
				ascending(stageThresholds) ? stageThresholds : d.stageThresholds,
				notNegative(undergroundWeight, d.undergroundWeight),
				notNegative(otherDimensionWeight, d.otherDimensionWeight),
				positive(groupRadius, MAX_RADIUS, d.groupRadius),
				positive(omenRadius, MAX_RANGE, d.omenRadius),
				tiersOutOfOrder ? d.sanityMax : max,
				tiersOutOfOrder ? d.tier1Below : tier1,
				tiersOutOfOrder ? d.tier2Below : tier2,
				tiersOutOfOrder ? d.tier3Below : tier3,
				notNegative(drainNightOutdoors, d.drainNightOutdoors),
				notNegative(drainDarkUnderground, d.drainDarkUnderground),
				notNegative(drainSeeingHorror, d.drainSeeingHorror),
				notNegative(restoreDaylight, d.restoreDaylight),
				notNegative(restoreFirelight, d.restoreFirelight),
				notNegative(restoreSleep, d.restoreSleep),
				lightLevel(darkLightLevel, d.darkLightLevel),
				lightLevel(fireLightLevel, d.fireLightLevel),
				soundMin,
				soundMax,
				positive(falseSoundDistance, MAX_RADIUS, d.falseSoundDistance),
				screechMin,
				screechMax,
				positive(falseScreechDistance, MAX_RADIUS, d.falseScreechDistance),
				phantomMin,
				phantomMax,
				phantomNearest,
				phantomFarthest,
				phantomVanish,
				positive(phantomStareSeconds, MAX_SECONDS, d.phantomStareSeconds),
				positive(phantomLifetimeTicks, MAX_TICKS, d.phantomLifetimeTicks),
				firstVisitMin,
				firstVisitMax,
				minNights,
				maxNights,
				screecherDodgedFactor > 0 && screecherDodgedFactor <= 1
						? screecherDodgedFactor : d.screecherDodgedFactor,
				floor,
				firstScreech,
				secondScreech,
				arrival,
				spawnDistance,
				searchRadius,
				notNegative(screecherSpawnRetries, d.screecherSpawnRetries),
				positive(screecherSpawnRetrySeconds, MAX_SECONDS, d.screecherSpawnRetrySeconds),
				positive(screecherSleepBlockRadius, MAX_RADIUS, d.screecherSleepBlockRadius),
				positive(screecherDriveOffDamage, d.screecherDriveOffDamage),
				screecherAdaptResist >= 0 && screecherAdaptResist <= 1
						? screecherAdaptResist : d.screecherAdaptResist,
				notNegative(screecherMaxAdaptations, d.screecherMaxAdaptations),
				notNegative(screecherSpeedPerReturn, d.screecherSpeedPerReturn),
				notNegative(screecherMaxSpeedBonus, d.screecherMaxSpeedBonus),
				positive(screecherSightRange, MAX_RANGE, d.screecherSightRange),
				positive(screecherReach, MAX_REACH, d.screecherReach),
				positive(screecherAttackDamage, d.screecherAttackDamage),
				screecherArmourPiercingShare >= 0 && screecherArmourPiercingShare <= 1
						? screecherArmourPiercingShare : d.screecherArmourPiercingShare,
				notNegative(screecherShieldDisableSeconds, MAX_SECONDS, d.screecherShieldDisableSeconds),
				positive(screecherAttackSeconds, MAX_SECONDS, d.screecherAttackSeconds),
				positive(screecherBaseSpeed, d.screecherBaseSpeed),
				positive(screecherLeaveSeconds, MAX_SECONDS, d.screecherLeaveSeconds),
				sinewMin,
				sinewMax,
				strangerMin,
				strangerMax,
				between(strangerRetrySeconds, 5, MAX_STRANGER_SECONDS, d.strangerRetrySeconds),
				strangerNearest,
				strangerFarthest,
				strangerSlip,
				strangerVanish,
				between(strangerSlipTicks, 5, 200, d.strangerSlipTicks),
				between(strangerLifetimeSeconds, 5, MAX_STRANGER_SECONDS, d.strangerLifetimeSeconds),
				between(strangerViewAngle, 10, 180, d.strangerViewAngle),
				between(strangerSearchTries, 1, 200, d.strangerSearchTries),
				between(strangerLowSanityTier, 1, MAX_SANITY_TIER, d.strangerLowSanityTier),
				between(strangerDuskTicks, 0, MAX_DUSK_TICKS, d.strangerDuskTicks),
				between(strangerVillageDistance, 8, MAX_RANGE, d.strangerVillageDistance),
				notNegative(strangerWindowChance, 1, d.strangerWindowChance),
				windowReach,
				windowVanish,
				between(strangerWindowLifetimeSeconds, 5, MAX_STRANGER_SECONDS, d.strangerWindowLifetimeSeconds),
				between(strangerSeenAngle, 1, 90, d.strangerSeenAngle),
				notNegative(strangerLeaveChance, 1, d.strangerLeaveChance),
				between(gauntFromStage, 1, MAX_STAGE, d.gauntFromStage),
				gauntMin,
				gauntMax,
				between(gauntPairFromStage, 1, MAX_STAGE + 1, d.gauntPairFromStage),
				between(gauntMaxNearPlayer, 1, 8, d.gauntMaxNearPlayer),
				between(gauntCapRadius, 16, 256, d.gauntCapRadius),
				between(gauntSpawnDistance, 16, 96, d.gauntSpawnDistance),
				between(gauntSpawnHeight, 8, 64, d.gauntSpawnHeight),
				between(gauntHealth, 1, 1024, d.gauntHealth),
				between(gauntFlySpeed, MIN_GAUNT_SPEED, MAX_GAUNT_SPEED, d.gauntFlySpeed),
				between(gauntCarrySpeed, MIN_GAUNT_SPEED, MAX_GAUNT_SPEED, d.gauntCarrySpeed),
				between(gauntGrabReach, 0.5, 6, d.gauntGrabReach),
				between(gauntApproachHeight, 2, 64, d.gauntApproachHeight),
				between(gauntSwoopDistance, 4, 64, d.gauntSwoopDistance),
				between(gauntCircleHeight, 4, 64, d.gauntCircleHeight),
				between(gauntCircleRadius, 2, 48, d.gauntCircleRadius),
				carryHeight,
				carryNearest,
				carryFarthest,
				between(gauntCarryTurnBackFactor, 2, 10, d.gauntCarryTurnBackFactor),
				dropHeight,
				between(gauntReleaseDamage, 1, 1024, d.gauntReleaseDamage),
				between(gauntPatienceSeconds, 1, 600, d.gauntPatienceSeconds),
				between(gauntLeaveDistance, 16, 256, d.gauntLeaveDistance),
				between(gauntLeaveSeconds, 1, 120, d.gauntLeaveSeconds),
				between(gauntGraceSeconds, 0, 3600, d.gauntGraceSeconds),
				hideMin,
				hideMax,
				between(gauntLanternRadius, 1, 48, d.gauntLanternRadius),
				between(gauntLandingSearch, 1, 32, d.gauntLandingSearch),
				between(deepOneFromStage, 1, MAX_STAGE, d.deepOneFromStage),
				between(deepOneRaidFromStage, 1, MAX_STAGE + 1, d.deepOneRaidFromStage),
				deepMin,
				deepMax,
				groupMin,
				groupMax,
				raidMin,
				raidMax,
				between(deepOneMaxNearPlayer, 1, 32, d.deepOneMaxNearPlayer),
				deepCapRadius,
				shoreDistance,
				deepNearest,
				deepFarthest,
				between(deepOneMinWaterSize, 16, 1024, d.deepOneMinWaterSize),
				between(deepOneMinWaterWidth, 1, 16, d.deepOneMinWaterWidth),
				landRange,
				between(deepOneHealth, 1, 1024, d.deepOneHealth),
				between(deepOneDamage, 0, 100, d.deepOneDamage),
				between(deepOneLandSpeed, 0.05, 1, d.deepOneLandSpeed),
				between(deepOneSwimSpeed, 0.1, 5, d.deepOneSwimSpeed),
				between(deepOneFollowRange, 8, 96, d.deepOneFollowRange),
				between(deepOnePull, 0, 2, d.deepOnePull),
				between(deepOneAirDrainSeconds, 0, 15, d.deepOneAirDrainSeconds),
				scaleMin,
				scaleMax,
				between(deepOneIdolChance, 0, 1, d.deepOneIdolChance),
				between(deepOneGrudgePerKill, 0, 8, d.deepOneGrudgePerKill),
				between(deepOneGrudgeMax, 0, 16, d.deepOneGrudgeMax),
				between(deepOneGrudgeHaste, 0, MAX_DEEP_ONE_GRUDGE_HASTE, d.deepOneGrudgeHaste),
				between(deepOneHorrorDistance, 0, 64, d.deepOneHorrorDistance),
				between(deepOnePatienceSeconds, 1, 600, d.deepOnePatienceSeconds),
				between(deepOneRetrySeconds, 1, 600, d.deepOneRetrySeconds),
				krakenMin,
				krakenMax,
				between(krakenMinDepth, 6, 64, d.krakenMinDepth),
				between(krakenStirSeconds, 1, 60, d.krakenStirSeconds),
				between(krakenSlowFactor, 0.05, 1, d.krakenSlowFactor),
				between(krakenTentacles, 1, 8, d.krakenTentacles),
				ringRadius,
				between(krakenRiseSeconds, 1, 20, d.krakenRiseSeconds),
				between(krakenGripSeconds, 1, 30, d.krakenGripSeconds),
				reach,
				between(krakenTentacleHealth, 1, 1024, d.krakenTentacleHealth),
				between(krakenCrushSeconds, 1, 120, d.krakenCrushSeconds),
				escapeDistance,
				between(krakenGraceSeconds, 0, MAX_KRAKEN_SECONDS, d.krakenGraceSeconds),
				between(krakenShadowDepth, 3, 32, d.krakenShadowDepth),
				tendonMin,
				tendonMax,
				between(krakenHorrorDistance, 0, 64, d.krakenHorrorDistance),
				between(krakenSeparation, 16, 256, d.krakenSeparation),
				between(krakenLoseSeconds, 1, 120, d.krakenLoseSeconds),
				swimMin,
				swimMax,
				between(krakenPullSpeed, 0.05, 1, d.krakenPullSpeed),
				between(krakenBeakDepth, MIN_KRAKEN_BEAK_DEPTH, 48, d.krakenBeakDepth),
				between(krakenBiteReach, 0.5, 4, d.krakenBiteReach),
				between(krakenBiteSeconds, 0.25, 10, d.krakenBiteSeconds),
				between(krakenBiteDamage, 1, 40, d.krakenBiteDamage),
				between(krakenSwimTentacleHealth, 1, 200, d.krakenSwimTentacleHealth),
				between(krakenDeepSwimRate, 0, 1, d.krakenDeepSwimRate),
				between(krakenSilhouetteDepth, 2, 128, d.krakenSilhouetteDepth),
				between(wardingFloatRadius, 1, 32, d.wardingFloatRadius),
				between(wardingFloatMinutes, 1, 600, d.wardingFloatMinutes),
				between(krakenHealth, 20, 5000, d.krakenHealth),
				between(krakenGuardedFactor, 0, 1, d.krakenGuardedFactor),
				between(krakenExposedSeconds, 0, 120, d.krakenExposedSeconds),
				inkMin,
				inkMax,
				killTendonMin,
				killTendonMax,
				between(krakenKillExperience, 0, 10000, d.krakenKillExperience),
				between(krakenKillRadius, 8, 512, d.krakenKillRadius),
				between(krakenKillQuietDays, 0, 100, d.krakenKillQuietDays));
	}

	private static boolean ascending(List<Integer> thresholds) {
		if (thresholds == null || thresholds.size() != STAGE_THRESHOLD_COUNT) {
			return false;
		}
		int previous = 0;
		for (Integer threshold : thresholds) {
			if (threshold == null || threshold <= previous) {
				return false;
			}
			previous = threshold;
		}
		return true;
	}

	private static int positive(int value, int fallback) {
		return positive(value, Integer.MAX_VALUE, fallback);
	}

	private static int positive(int value, int max, int fallback) {
		return value > 0 && value <= max ? value : fallback;
	}

	private static double positive(double value, double fallback) {
		return positive(value, Double.MAX_VALUE, fallback);
	}

	private static double positive(double value, double max, double fallback) {
		return value > 0 && value <= max ? value : fallback;
	}

	private static int notNegative(int value, int fallback) {
		return notNegative(value, Integer.MAX_VALUE, fallback);
	}

	private static int notNegative(int value, int max, int fallback) {
		return value >= 0 && value <= max ? value : fallback;
	}

	private static double notNegative(double value, double fallback) {
		return notNegative(value, Double.MAX_VALUE, fallback);
	}

	private static double notNegative(double value, double max, double fallback) {
		return value >= 0 && value <= max ? value : fallback;
	}

	private static int between(int value, int min, int max, int fallback) {
		return value >= min && value <= max ? value : fallback;
	}

	private static double between(double value, double min, double max, double fallback) {
		return value >= min && value <= max ? value : fallback;
	}

	private static int lightLevel(int value, int fallback) {
		return value >= 0 && value <= MAX_LIGHT_LEVEL ? value : fallback;
	}
}
