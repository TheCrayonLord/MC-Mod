package io.github.thecrayonlord.eldritchhorror.core;

/** How much of the harm that a player does to the kraken is still there when it next comes for them. */
public final class KrakenWounds {
	private KrakenWounds() {
	}

	/** What an encounter leaves of this harm. */
	public static double kept(double harm, HorrorConfig c) {
		return c.kraken().woundHealDays() > 0 ? harm * c.kraken().woundKeepShare() : 0;
	}

	/** What is left of this harm so many ticks later. All harm heals equally fast, and the greatest takes all the days. */
	public static double left(double harm, long ticks, HorrorConfig c) {
		if (c.kraken().woundHealDays() <= 0) {
			return 0;
		}
		double days = Math.max(0, ticks) / (double) KrakenKill.TICKS_PER_DAY;
		return Math.max(0, harm - c.krakenFight().health() * days / c.kraken().woundHealDays());
	}

	/** The health with which it comes if there is this much harm left. It is never dead before it is struck. */
	public static double healthWith(double harm, HorrorConfig c) {
		return Math.max(1, c.krakenFight().health() - harm);
	}
}
