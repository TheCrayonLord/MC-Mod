package io.github.thecrayonlord.eldritchhorror.core.settings;

import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.between;

/** When the kraken comes, and how it takes boats and swimmers. */
public record KrakenSettings(
		/* Time afloat on deep water between one player's encounters with the kraken. */
		int minSeconds,
		int maxSeconds,
		/* How many blocks of water there must be under the boat. */
		int minDepth,
		/* How long the boat is only slowed while something passes under it, and the share of its speed it keeps. */
		int stirSeconds,
		double slowFactor,
		/* How many tentacles rise, and how far from the boat, in blocks. Farther than usual, swords do not reach them. */
		int tentacles,
		double ringRadius,
		/* How long they take to rise, and how long a risen one takes to take hold. */
		int riseSeconds,
		int gripSeconds,
		/* How far from its place one can take hold, in blocks. */
		double reach,
		double tentacleHealth,
		/* How long the boat bears being gripped, counted for each tentacle that grips, before it breaks.
		   As it is, an iron sword frees it if its bearer starts within four seconds. */
		int crushSeconds,
		/* How far off, in blocks, a boat that none holds has got away at once. */
		int escapeDistance,
		/* How long after an encounter the same player is left alone. */
		int graceSeconds,
		/* How far under the surface the shape passes, in blocks. */
		int shadowDepth,
		/* How many tendons a cut tentacle drops. */
		int tendonMin,
		int tendonMax,
		/* Within this many blocks and in view, it counts as seeing a horror. */
		int horrorDistance,
		/* No encounter begins this near to another, in blocks. */
		int separation,
		/* How long a boat must be out of reach of every tentacle to be rid of them, wherever it is. */
		int loseSeconds,
		/* Time swimming on deep water until the kraken comes for one player. Short, as a boat is the safe way across. */
		int swimMinSeconds,
		int swimMaxSeconds,
		/* How fast it pulls a swimmer to its beak, in blocks a tick. */
		double pullSpeed,
		/* How far under the surface the beak is, in blocks. Less where the body would be in the sea bed. */
		int beakDepth,
		/* So near to the beak, in blocks, a swimmer is bitten. */
		double biteReach,
		double biteSeconds,
		double biteDamage,
		/* Health of a tentacle that holds a swimmer. One that holds a boat has tentacleHealth. */
		double swimTentacleHealth,
		/* How fast the time until it comes runs for a swimmer far down, as a share of how fast it does at the surface. */
		double deepSwimRate,
		/* How far under the surface that is. Nearer to it, they stand out more against the sky. */
		int silhouetteDepth,
		/* In how many days of the game it would heal from no health at all. With 0 it comes back whole every time. */
		double woundHealDays,
		/* The share of the harm that a player does to it in an encounter that is still there for them at its end. */
		double woundKeepShare) {

	private static final int MAX_KRAKEN_SECONDS = 2 * 60 * 60;
	private static final int MAX_KRAKEN_SWIM_SECONDS = 600;
	public static final int MIN_KRAKEN_BEAK_DEPTH = 4;
	/* A ring that is narrower than this would stand in the boat. */
	private static final double MIN_KRAKEN_RING_RADIUS = 2;
	/** From any farther, one in the back seat could not strike the tentacle that is the farthest from them. */
	private static final double MAX_KRAKEN_RING_RADIUS = 4.25;
	private static final double MAX_KRAKEN_REACH = 16;
	/* A boat has got away only once it is this much beyond the reach of a tentacle. */
	private static final int KRAKEN_ESCAPE_BEYOND_REACH = 2;
	/* What that comes to for the shortest reach there can be. */
	private static final int MIN_KRAKEN_ESCAPE_DISTANCE = (int) MIN_KRAKEN_RING_RADIUS + KRAKEN_ESCAPE_BEYOND_REACH;

	public static KrakenSettings defaults() {
		return new KrakenSettings(
				240, 900, 20, 8, 0.4, 4, 4.0, 2, 3, 6.0, 16.0, 14, 24, 900, 8, 0, 1, 24, 64, 10, 20, 60, 0.25, 14,
				1.5, 1.0, 6.0, 28.0, 0.1, 24, 3.0, 0.5);
	}

	/** These settings with every unusable value replaced by its default. */
	public KrakenSettings sanitized() {
		KrakenSettings d = defaults();

		int min = between(minSeconds, 10, MAX_KRAKEN_SECONDS, d.minSeconds);
		int max = between(maxSeconds, 10, MAX_KRAKEN_SECONDS, d.maxSeconds);
		if (min > max) {
			min = d.minSeconds;
			max = d.maxSeconds;
		}
		int swimMin = between(swimMinSeconds, 5, MAX_KRAKEN_SWIM_SECONDS, d.swimMinSeconds);
		int swimMax = between(swimMaxSeconds, 5, MAX_KRAKEN_SWIM_SECONDS, d.swimMaxSeconds);
		if (swimMin > swimMax) {
			swimMin = d.swimMinSeconds;
			swimMax = d.swimMaxSeconds;
		}
		double ringRadius = between(this.ringRadius, MIN_KRAKEN_RING_RADIUS, MAX_KRAKEN_RING_RADIUS, d.ringRadius);
		double reach = between(this.reach, MIN_KRAKEN_RING_RADIUS, MAX_KRAKEN_REACH, d.reach);
		int escapeDistance = between(this.escapeDistance, MIN_KRAKEN_ESCAPE_DISTANCE, 96, d.escapeDistance);
		if (ringRadius > reach || reach + KRAKEN_ESCAPE_BEYOND_REACH > escapeDistance) {
			// None could grip from its place, or a boat would count as away while still within reach.
			ringRadius = d.ringRadius;
			reach = d.reach;
			escapeDistance = d.escapeDistance;
		}
		int tendonMin = between(this.tendonMin, 0, 4, d.tendonMin);
		int tendonMax = between(this.tendonMax, 0, 4, d.tendonMax);
		if (tendonMin > tendonMax) {
			tendonMin = d.tendonMin;
			tendonMax = d.tendonMax;
		}

		return new KrakenSettings(
				min,
				max,
				between(minDepth, 6, 64, d.minDepth),
				between(stirSeconds, 1, 60, d.stirSeconds),
				between(slowFactor, 0.05, 1, d.slowFactor),
				between(tentacles, 1, 8, d.tentacles),
				ringRadius,
				between(riseSeconds, 1, 20, d.riseSeconds),
				between(gripSeconds, 1, 30, d.gripSeconds),
				reach,
				between(tentacleHealth, 1, 1024, d.tentacleHealth),
				between(crushSeconds, 1, 120, d.crushSeconds),
				escapeDistance,
				between(graceSeconds, 0, MAX_KRAKEN_SECONDS, d.graceSeconds),
				between(shadowDepth, 3, 32, d.shadowDepth),
				tendonMin,
				tendonMax,
				between(horrorDistance, 0, 64, d.horrorDistance),
				between(separation, 16, 256, d.separation),
				between(loseSeconds, 1, 120, d.loseSeconds),
				swimMin,
				swimMax,
				between(pullSpeed, 0.05, 1, d.pullSpeed),
				between(beakDepth, MIN_KRAKEN_BEAK_DEPTH, 48, d.beakDepth),
				between(biteReach, 0.5, 4, d.biteReach),
				between(biteSeconds, 0.25, 10, d.biteSeconds),
				between(biteDamage, 1, 40, d.biteDamage),
				between(swimTentacleHealth, 1, 200, d.swimTentacleHealth),
				between(deepSwimRate, 0, 1, d.deepSwimRate),
				between(silhouetteDepth, 2, 128, d.silhouetteDepth),
				between(woundHealDays, 0, 100, d.woundHealDays),
				between(woundKeepShare, 0, 1, d.woundKeepShare));
	}
}
