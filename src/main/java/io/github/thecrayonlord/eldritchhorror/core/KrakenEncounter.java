package io.github.thecrayonlord.eldritchhorror.core;

/**
 * The course of one encounter with the kraken: something stirs under the boat, which slows, then tentacles rise
 * and take hold of it, and grip it until it breaks, or they are cut, or they lose it.
 *
 * <p>A tentacle <em>holds</em> the boat from the moment it starts to rise, if the boat is within its reach. Once it
 * has held it for long enough it <em>grips</em> it too, which is what crushes the boat.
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
	 * @param ticksUnheld ticks since a risen tentacle last held the boat
	 * @param end why it ended, or {@code NONE} while it goes on
	 */
	public record State(Phase phase, int ticksInPhase, double crush, int ticksUnheld, End end) {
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
			int tentaclesHolding, int tentaclesGripping, double distanceFromCentre, HorrorConfig c) {
		if (s.phase() == Phase.ENDED) {
			return s;
		}
		if (!boatExists) {
			return ended(End.BOAT_GONE, s.crush());
		}
		if (s.phase() == Phase.STIRRING) {
			return depthBelow < c.kraken().minDepth()
					? ended(End.SHALLOWS, s.crush())
					: after(s, c.kraken().stirSeconds(), Phase.RISING, 0, 0);
		}
		double crush = s.crush() + (double) tentaclesGripping / TICKS_PER_SECOND;
		int unheld = tentaclesHolding > 0 ? 0 : s.ticksUnheld() + 1;
		if (tentaclesGripping > 0 && crush >= c.kraken().crushSeconds() - ROUNDING) {
			return ended(End.CRUSHED, crush);
		}
		if (tentaclesAlive == 0) {
			return ended(End.ALL_CUT, crush);
		}
		if (tentaclesHolding == 0 && (distanceFromCentre >= c.kraken().escapeDistance()
				|| unheld >= c.kraken().loseSeconds() * TICKS_PER_SECOND)) {
			return ended(End.ESCAPED, crush);
		}
		return s.phase() == Phase.RISING
				? after(s, c.kraken().riseSeconds(), Phase.GRIPPING, crush, unheld)
				: new State(Phase.GRIPPING, s.ticksInPhase() + 1, crush, unheld, End.NONE);
	}

	/** The share of its speed that the boat keeps. */
	public static double boatSpeedFactor(Phase p, int tentaclesHolding, HorrorConfig c) {
		return switch (p) {
			case STIRRING -> c.kraken().slowFactor();
			case RISING, GRIPPING -> tentaclesHolding > 0 ? 0 : c.kraken().slowFactor();
			case ENDED -> 1;
		};
	}

	private static State after(State s, int seconds, Phase next, double crush, int unheld) {
		int ticks = s.ticksInPhase() + 1;
		return ticks >= seconds * TICKS_PER_SECOND
				? new State(next, 0, crush, unheld, End.NONE)
				: new State(s.phase(), ticks, crush, unheld, End.NONE);
	}

	private static State ended(End end, double crush) {
		return new State(Phase.ENDED, 0, crush, 0, end);
	}
}
