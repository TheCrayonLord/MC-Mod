package io.github.thecrayonlord.eldritchhorror.core;

/** What it takes to kill the kraken of an encounter, and for how long it is quiet after that. */
public final class KrakenKill {
	private static final int TICKS_PER_DAY = 24000;
	/** As long as anything that lives is spared after a blow, so that clicking fast is no use. */
	private static final int TICKS_BETWEEN_BLOWS = 10;

	private KrakenKill() {
	}

	/** The blow that counts for one player just now: how much damage it did, and when it was. */
	public record Blow(double damage, int tick) {
		/** For one who has not struck yet. */
		public static final Blow NONE = new Blow(0, -TICKS_BETWEEN_BLOWS);

		private boolean lasts(int now) {
			return now - tick < TICKS_BETWEEN_BLOWS;
		}

		/** The one that counts once they strike again. So soon after this, that is the greater one, and the time runs on. */
		public static Blow after(Blow last, double damage, int now) {
			return !last.lasts(now) ? new Blow(damage, now) : new Blow(Math.max(damage, last.damage), last.tick);
		}

		/** How much a blow does that comes after this one: so soon after it, only what it is greater by. */
		public static double counted(Blow last, double damage, int now) {
			return !last.lasts(now) ? damage : Math.max(0, damage - last.damage);
		}
	}

	/**
	 * What health it has left once its beak is struck.
	 *
	 * @param blow the damage that it would do to anything without armour
	 * @param exposed whether all its tentacles are cut
	 */
	public static double healthAfter(double health, double blow, boolean exposed, HorrorConfig c) {
		return Math.max(0, health - blow * (exposed ? 1 : c.krakenFight().guardedFactor()));
	}

	/** How long it comes for nobody who was there when it died, in ticks. */
	public static long quietTicks(HorrorConfig c) {
		return (long) c.krakenFight().killQuietDays() * TICKS_PER_DAY;
	}

	/** How many days that is, of which the last may have begun. */
	public static int quietDays(long ticks) {
		return (int) Math.ceilDiv(ticks, (long) TICKS_PER_DAY);
	}
}
