package io.github.thecrayonlord.eldritchhorror.core;

/**
 * The course of one encounter with the kraken: something stirs under the boat, which slows, then tentacles rise
 * and grip it until it breaks, or they are cut, or it gets away.
 */
public final class KrakenEncounter {
	private static final int TICKS_PER_SECOND = 20;
	/* Twentieths of a second do not add up exactly. */
	private static final double ROUNDING = 1e-6;

	public enum Phase {
		STIRRING, RISING, GRIPPING, ENDED
	}

	public enum End {
		NONE, SHALLOWS, ALL_CUT, ESCAPED, CRUSHED, BOAT_GONE
	}

	/**
	 * @param ticksInPhase ticks since the phase began
	 * @param crush the seconds for which the boat has been gripped, counted for each tentacle that grips
	 * @param end why it ended, or {@code NONE} while it goes on
	 */
	public record State(Phase phase, int ticksInPhase, double crush, End end) {
	}

	private KrakenEncounter() {
	}

	/**
	 * The state one tick on. A boat that has been left is gripped and crushed like any other, so whether it has a
	 * rider changes nothing.
	 *
	 * @param distanceFromCentre how far the boat is from where the tentacles rose round it, in blocks
	 */
	public static State next(State s, boolean boatExists, boolean hasRider, int depthBelow, int tentaclesAlive,
			int tentaclesGripping, double distanceFromCentre, HorrorConfig c) {
		if (s.phase() == Phase.ENDED) {
			return s;
		}
		if (!boatExists) {
			return ended(End.BOAT_GONE, s.crush());
		}
		return switch (s.phase()) {
			case STIRRING -> depthBelow < c.krakenMinDepth()
					? ended(End.SHALLOWS, s.crush())
					: after(s, c.krakenStirSeconds(), Phase.RISING);
			case RISING -> after(s, c.krakenRiseSeconds(), Phase.GRIPPING);
			case GRIPPING -> gripping(s, tentaclesAlive, tentaclesGripping, distanceFromCentre, c);
			case ENDED -> s;
		};
	}

	/** The share of its speed that the boat keeps. */
	public static double boatSpeedFactor(Phase p, int tentaclesGripping, HorrorConfig c) {
		if (p == Phase.ENDED) {
			return 1;
		}
		if (tentaclesGripping > 0) {
			return 0;
		}
		return p == Phase.GRIPPING ? 1 : c.krakenSlowFactor();
	}

	private static State after(State s, int seconds, Phase next) {
		int ticks = s.ticksInPhase() + 1;
		return ticks >= seconds * TICKS_PER_SECOND
				? new State(next, 0, s.crush(), End.NONE)
				: new State(s.phase(), ticks, s.crush(), End.NONE);
	}

	private static State gripping(State s, int alive, int gripping, double distance, HorrorConfig c) {
		double crush = s.crush() + (double) gripping / TICKS_PER_SECOND;
		if (crush >= c.krakenCrushSeconds() - ROUNDING) {
			return ended(End.CRUSHED, crush);
		}
		if (alive == 0) {
			return ended(End.ALL_CUT, crush);
		}
		if (gripping == 0 && distance >= c.krakenEscapeDistance()) {
			return ended(End.ESCAPED, crush);
		}
		return new State(Phase.GRIPPING, s.ticksInPhase() + 1, crush, End.NONE);
	}

	private static State ended(End end, double crush) {
		return new State(Phase.ENDED, 0, crush, end);
	}
}
