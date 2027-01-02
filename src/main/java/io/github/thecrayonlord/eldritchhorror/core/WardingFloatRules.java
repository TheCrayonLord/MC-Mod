package io.github.thecrayonlord.eldritchhorror.core;

/** How long a warding float on a boat lasts, which it is only used up for while it keeps somebody safe. */
public final class WardingFloatRules {
	private static final int TICKS_PER_MINUTE = 20 * 60;
	/** In how many steps it is seen to go out. */
	public static final int STEPS = 3;

	private WardingFloatRules() {
	}

	/** @param used the ticks for which it has kept the kraken away */
	public static boolean isSpent(int used, HorrorConfig c) {
		return used >= ticks(c);
	}

	/** How brightly it shines, from {@link #STEPS} while it is fresh to 1, and 0 once it is spent. */
	public static int shine(int used, HorrorConfig c) {
		return isSpent(used, c) ? 0 : Math.ceilDiv((ticks(c) - used) * STEPS, ticks(c));
	}

	private static int ticks(HorrorConfig c) {
		return c.wardingFloat().minutes() * TICKS_PER_MINUTE;
	}
}
