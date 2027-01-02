package io.github.thecrayonlord.eldritchhorror.core;

/** How much of the harm that a player does to the kraken is still there when it next comes for them. */
public final class KrakenWounds {
	private KrakenWounds() {
	}

	/**
	 * The harm that is there after an encounter for one who struck it: a share of what their own blows did in that, on top
	 * of all that was left of earlier ones. Never so much that it would come with no health.
	 *
	 * @param before what was left for them as the encounter began
	 * @param dealt what their blows took from it in this one
	 */
	public static double owed(double before, double dealt, HorrorConfig c) {
		if (c.kraken().woundHealDays() <= 0) {
			return 0;
		}
		return Math.min(c.krakenFight().health() - 1, before + c.kraken().woundKeepShare() * dealt);
	}

	/**
	 * What is left of this harm so many ticks later. All harm heals equally fast, and the greatest takes all the days. Harm
	 * from a time when it had more health than now counts as no more than all that it has.
	 */
	public static double left(double harm, long ticks, HorrorConfig c) {
		if (c.kraken().woundHealDays() <= 0) {
			return 0;
		}
		double days = Math.max(0, ticks) / (double) KrakenKill.TICKS_PER_DAY;
		int full = c.krakenFight().health();
		return Math.max(0, Math.min(harm, full) - full * days / c.kraken().woundHealDays());
	}

	/** The health with which it comes if there is this much harm left. It is never dead before it is struck. */
	public static double healthWith(double harm, HorrorConfig c) {
		return Math.max(1, c.krakenFight().health() - harm);
	}
}
