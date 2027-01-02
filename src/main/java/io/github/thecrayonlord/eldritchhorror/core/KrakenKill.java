package io.github.thecrayonlord.eldritchhorror.core;

/** What it takes to kill the kraken of an encounter, and for how long it is quiet after that. */
public final class KrakenKill {
	private static final int TICKS_PER_DAY = 24000;

	private KrakenKill() {
	}

	/**
	 * What health it has left once its beak is struck.
	 *
	 * @param blow the damage that it would do to anything without armour
	 * @param exposed whether all its tentacles are cut
	 */
	public static double healthAfter(double health, double blow, boolean exposed, HorrorConfig c) {
		return Math.max(0, health - blow * (exposed ? 1 : c.krakenGuardedFactor()));
	}

	/** How long it comes for nobody who was there when it died, in ticks. */
	public static long quietTicks(HorrorConfig c) {
		return (long) c.krakenKillQuietDays() * TICKS_PER_DAY;
	}

	/** How many days that is, of which the last may have begun. */
	public static int quietDays(long ticks) {
		return (int) Math.ceilDiv(ticks, (long) TICKS_PER_DAY);
	}
}
