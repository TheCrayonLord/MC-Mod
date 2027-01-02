package io.github.thecrayonlord.eldritchhorror.core.settings;

import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.between;
import static io.github.thecrayonlord.eldritchhorror.core.settings.NightSettings.MAX_STAGE;

/** When Deep Ones raid, where they come ashore, and what they can do. */
public record DeepOneSettings(
		/* The stage from which Deep Ones raid, and from which they come in larger raids (8 is never). */
		int fromStage,
		int raidFromStage,
		/* Time between raids on one player, counted only while a raid could come. */
		int minSeconds,
		int maxSeconds,
		/* How many come before the larger raids begin, and in a larger raid. */
		int groupMin,
		int groupMax,
		int raidMin,
		int raidMax,
		/* How many can be near one player at once, and how near one counts towards that, in blocks. That is no nearer than they come out. */
		int maxNearPlayer,
		int capRadius,
		/* How near suitable water a player must be to be raided, in blocks. No more than they go from it. */
		int shoreDistance,
		/* How far from the player, in blocks, one comes out of the water. */
		int spawnMinDistance,
		int spawnMaxDistance,
		/* How many blocks of surface a body of water needs to count as a coast or river. */
		int minWaterSize,
		/* How wide the water must be, both ways, round the place where one comes up, in blocks. */
		int minWaterWidth,
		/* How far from its water one goes, in blocks. */
		int landRange,
		double health,
		double damage,
		double landSpeed,
		double swimSpeed,
		int followRange,
		/* The speed a struck player is given toward the water, in blocks per tick, and the air one hit takes. */
		double pull,
		int airDrainSeconds,
		/* How many deep scales one drops, and the chance, from 0 to 1, of a sea idol. */
		int scaleMin,
		int scaleMax,
		double idolChance,
		/* What a kill adds to the killer's grudge, its limit, and the share of the wait each point removes. */
		int grudgePerKill,
		int grudgeMax,
		double grudgeHaste,
		/* Within this many blocks and in view, one counts as seeing a horror. */
		int horrorDistance,
		/* How long one that has nobody to hunt waits under water before it is gone. */
		int patienceSeconds,
		/* How soon a raid that found no way ashore is tried again. */
		int retrySeconds) {

	private static final int MAX_DEEP_ONE_SECONDS = 2 * 60 * 60;
	private static final int MAX_DEEP_ONE_SPAWN_DISTANCE = 96;
	/* The Deep Ones' farthest spawn distance is this much beyond the nearest, to leave room to come out. */
	private static final int DEEP_ONE_SPAWN_SPREAD = 4;
	/* With no more than this, the wait is not taken away altogether by the largest grudge there can be. */
	private static final double MAX_DEEP_ONE_GRUDGE_HASTE = 0.2;

	public static DeepOneSettings defaults() {
		return new DeepOneSettings(
				2, 4, 300, 900, 3, 4, 6, 8, 12, 64, 20, 20, 40, 200, 5, 24, 24.0, 5.0, 0.23, 1.6, 32, 0.5, 4, 0, 2,
				0.05, 1, 4, 0.15, 16, 30, 10);
	}

	/** These settings with every unusable value replaced by its default. */
	public DeepOneSettings sanitized() {
		DeepOneSettings d = defaults();

		int min = between(minSeconds, 10, MAX_DEEP_ONE_SECONDS, d.minSeconds);
		int max = between(maxSeconds, 10, MAX_DEEP_ONE_SECONDS, d.maxSeconds);
		if (min > max) {
			min = d.minSeconds;
			max = d.maxSeconds;
		}
		int groupMin = between(this.groupMin, 1, 12, d.groupMin);
		int groupMax = between(this.groupMax, 1, 12, d.groupMax);
		if (groupMin > groupMax) {
			groupMin = d.groupMin;
			groupMax = d.groupMax;
		}
		int raidMin = between(this.raidMin, 1, 16, d.raidMin);
		int raidMax = between(this.raidMax, 1, 16, d.raidMax);
		if (raidMin > raidMax) {
			raidMin = d.raidMin;
			raidMax = d.raidMax;
		}
		int nearest = between(spawnMinDistance, 8, 64, d.spawnMinDistance);
		int farthest = between(spawnMaxDistance, 8 + DEEP_ONE_SPAWN_SPREAD, MAX_DEEP_ONE_SPAWN_DISTANCE,
				d.spawnMaxDistance);
		if (nearest + DEEP_ONE_SPAWN_SPREAD > farthest) {
			nearest = d.spawnMinDistance;
			farthest = d.spawnMaxDistance;
		}
		int capRadius = between(this.capRadius, 16, 256, d.capRadius);
		if (capRadius < farthest) {
			// Those that have just come out would not count towards how many there can be.
			capRadius = d.capRadius;
			nearest = d.spawnMinDistance;
			farthest = d.spawnMaxDistance;
		}
		int shoreDistance = between(this.shoreDistance, 8, 96, d.shoreDistance);
		int landRange = between(this.landRange, 8, 96, d.landRange);
		if (shoreDistance > landRange) {
			// They would be sent after players whom they turn back before reaching.
			shoreDistance = d.shoreDistance;
			landRange = d.landRange;
		}
		int scaleMin = between(this.scaleMin, 0, 8, d.scaleMin);
		int scaleMax = between(this.scaleMax, 0, 8, d.scaleMax);
		if (scaleMin > scaleMax) {
			scaleMin = d.scaleMin;
			scaleMax = d.scaleMax;
		}

		return new DeepOneSettings(
				between(fromStage, 1, MAX_STAGE, d.fromStage),
				between(raidFromStage, 1, MAX_STAGE + 1, d.raidFromStage),
				min,
				max,
				groupMin,
				groupMax,
				raidMin,
				raidMax,
				between(maxNearPlayer, 1, 32, d.maxNearPlayer),
				capRadius,
				shoreDistance,
				nearest,
				farthest,
				between(minWaterSize, 16, 1024, d.minWaterSize),
				between(minWaterWidth, 1, 16, d.minWaterWidth),
				landRange,
				between(health, 1, 1024, d.health),
				between(damage, 0, 100, d.damage),
				between(landSpeed, 0.05, 1, d.landSpeed),
				between(swimSpeed, 0.1, 5, d.swimSpeed),
				between(followRange, 8, 96, d.followRange),
				between(pull, 0, 2, d.pull),
				between(airDrainSeconds, 0, 15, d.airDrainSeconds),
				scaleMin,
				scaleMax,
				between(idolChance, 0, 1, d.idolChance),
				between(grudgePerKill, 0, 8, d.grudgePerKill),
				between(grudgeMax, 0, 16, d.grudgeMax),
				between(grudgeHaste, 0, MAX_DEEP_ONE_GRUDGE_HASTE, d.grudgeHaste),
				between(horrorDistance, 0, 64, d.horrorDistance),
				between(patienceSeconds, 1, 600, d.patienceSeconds),
				between(retrySeconds, 1, 600, d.retrySeconds));
	}
}
