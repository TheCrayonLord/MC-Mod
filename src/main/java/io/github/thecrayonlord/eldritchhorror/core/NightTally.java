package io.github.thecrayonlord.eldritchhorror.core;

/** How much one dusk-to-dawn period adds to a player's night count. */
public final class NightTally {
	private NightTally() {
	}

	/**
	 * The average weight of the ticks the player was present for: 1.0 on the surface, less
	 * underground or in another dimension. Sleeping counts as a full night; a night with no
	 * ticks at all counts for nothing.
	 */
	public static double weight(long surfaceTicks, long undergroundTicks, long otherDimTicks, boolean slept,
			HorrorConfig c) {
		if (slept) {
			return 1.0;
		}
		long totalTicks = surfaceTicks + undergroundTicks + otherDimTicks;
		if (totalTicks == 0) {
			return 0.0;
		}
		double weightedTicks = surfaceTicks
				+ undergroundTicks * c.nights().undergroundWeight()
				+ otherDimTicks * c.nights().otherDimensionWeight();
		return weightedTicks / totalTicks;
	}

	/** Whether a place in the Overworld is underground: below sea level and roofed over. All else is surface. */
	public static boolean isUnderground(boolean openSky, int y, int seaLevel) {
		return !openSky && y < seaLevel;
	}
}
