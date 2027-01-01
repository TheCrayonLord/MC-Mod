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
		int screecherSinewMax) {

	private static final int STAGE_THRESHOLD_COUNT = 6;
	private static final int MAX_LIGHT_LEVEL = 15;
	private static final int MAX_STACK = 64;
	/* The screecher searches every block in reach for an opening, so the work grows with the cube of this. */
	private static final double MAX_REACH = 16;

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
				8, 15, 0.5, 3,
				0, 75, 150,
				48, 16, 5, 2, 64,
				150, 0.5, 4, 0.05, 0.3,
				48,
				4.5, 9.0, 0.5, 5, 1.0, 0.36,
				10, 1, 2);
	}

	/** The highest stage: one more than the number of thresholds, as the first stage needs none. */
	public int lastStage() {
		return stageThresholds.size() + 1;
	}

	/** This config with every unusable value replaced by its default. */
	public HorrorConfig sanitized() {
		HorrorConfig d = defaults();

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
		int arrival = notNegative(screecherArrivalSeconds, d.screecherArrivalSeconds);
		if (firstScreech > secondScreech || secondScreech > arrival) {
			firstScreech = d.screecherFirstScreechSeconds;
			secondScreech = d.screecherSecondScreechSeconds;
			arrival = d.screecherArrivalSeconds;
		}

		int soundMin = positive(falseSoundMinSeconds, d.falseSoundMinSeconds);
		int soundMax = positive(falseSoundMaxSeconds, d.falseSoundMaxSeconds);
		if (soundMin > soundMax) {
			soundMin = d.falseSoundMinSeconds;
			soundMax = d.falseSoundMaxSeconds;
		}
		int screechMin = positive(falseScreechMinSeconds, d.falseScreechMinSeconds);
		int screechMax = positive(falseScreechMaxSeconds, d.falseScreechMaxSeconds);
		if (screechMin > screechMax) {
			screechMin = d.falseScreechMinSeconds;
			screechMax = d.falseScreechMaxSeconds;
		}

		int phantomMin = positive(phantomMinSeconds, d.phantomMinSeconds);
		int phantomMax = positive(phantomMaxSeconds, d.phantomMaxSeconds);
		if (phantomMin > phantomMax) {
			phantomMin = d.phantomMinSeconds;
			phantomMax = d.phantomMaxSeconds;
		}
		int phantomNearest = positive(phantomMinDistance, d.phantomMinDistance);
		int phantomFarthest = positive(phantomMaxDistance, d.phantomMaxDistance);
		int phantomVanish = positive(phantomVanishDistance, d.phantomVanishDistance);
		if (phantomVanish >= phantomNearest || phantomNearest >= phantomFarthest) {
			// It would vanish as it appeared, or have nowhere to appear.
			phantomNearest = d.phantomMinDistance;
			phantomFarthest = d.phantomMaxDistance;
			phantomVanish = d.phantomVanishDistance;
		}

		int spawnDistance = positive(screecherSpawnDistance, d.screecherSpawnDistance);
		int searchRadius = notNegative(screecherSpawnSearchRadius, d.screecherSpawnSearchRadius);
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

		double max = positive(sanityMax, d.sanityMax);
		double tier1 = positive(tier1Below, d.tier1Below);
		double tier2 = positive(tier2Below, d.tier2Below);
		double tier3 = positive(tier3Below, d.tier3Below);
		boolean tiersOutOfOrder = !(max > tier1 && tier1 > tier2 && tier2 > tier3);

		return new HorrorConfig(
				ascending(stageThresholds) ? stageThresholds : d.stageThresholds,
				notNegative(undergroundWeight, d.undergroundWeight),
				notNegative(otherDimensionWeight, d.otherDimensionWeight),
				positive(groupRadius, d.groupRadius),
				positive(omenRadius, d.omenRadius),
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
				positive(falseSoundDistance, d.falseSoundDistance),
				screechMin,
				screechMax,
				positive(falseScreechDistance, d.falseScreechDistance),
				phantomMin,
				phantomMax,
				phantomNearest,
				phantomFarthest,
				phantomVanish,
				positive(phantomStareSeconds, d.phantomStareSeconds),
				positive(phantomLifetimeTicks, d.phantomLifetimeTicks),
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
				positive(screecherSpawnRetrySeconds, d.screecherSpawnRetrySeconds),
				positive(screecherSleepBlockRadius, d.screecherSleepBlockRadius),
				positive(screecherDriveOffDamage, d.screecherDriveOffDamage),
				screecherAdaptResist >= 0 && screecherAdaptResist <= 1
						? screecherAdaptResist : d.screecherAdaptResist,
				notNegative(screecherMaxAdaptations, d.screecherMaxAdaptations),
				notNegative(screecherSpeedPerReturn, d.screecherSpeedPerReturn),
				notNegative(screecherMaxSpeedBonus, d.screecherMaxSpeedBonus),
				positive(screecherSightRange, d.screecherSightRange),
				screecherReach <= MAX_REACH ? positive(screecherReach, d.screecherReach) : d.screecherReach,
				positive(screecherAttackDamage, d.screecherAttackDamage),
				screecherArmourPiercingShare >= 0 && screecherArmourPiercingShare <= 1
						? screecherArmourPiercingShare : d.screecherArmourPiercingShare,
				notNegative(screecherShieldDisableSeconds, d.screecherShieldDisableSeconds),
				positive(screecherAttackSeconds, d.screecherAttackSeconds),
				positive(screecherBaseSpeed, d.screecherBaseSpeed),
				positive(screecherLeaveSeconds, d.screecherLeaveSeconds),
				sinewMin,
				sinewMax);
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
		return value > 0 ? value : fallback;
	}

	private static double positive(double value, double fallback) {
		return value > 0 && Double.isFinite(value) ? value : fallback;
	}

	private static int notNegative(int value, int fallback) {
		return value >= 0 ? value : fallback;
	}

	private static double notNegative(double value, double fallback) {
		return value >= 0 && Double.isFinite(value) ? value : fallback;
	}

	private static int lightLevel(int value, int fallback) {
		return value >= 0 && value <= MAX_LIGHT_LEVEL ? value : fallback;
	}
}
