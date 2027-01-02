package io.github.thecrayonlord.eldritchhorror.core;

/** When the kraken may come for a boat or for a swimmer. It is not held back by stage. */
public final class KrakenRules {
	/** As far as this under the surface, in blocks, a swimmer's eyes are as good as at it. */
	private static final double AT_THE_SURFACE = 1;

	private KrakenRules() {
	}

	/**
	 * Whether an encounter may begin for the boat of this player.
	 *
	 * @param depthBelow blocks of water under the boat
	 * @param inGrace whether the player is still being left alone after the last encounter
	 * @param encounterNear whether there is already an encounter nearby, which this boat would share
	 */
	public static boolean mayCome(boolean inBoat, boolean overworld, boolean oceanBiome, int depthBelow,
			boolean inGrace, boolean encounterNear, boolean creativeOrSpectator, boolean peaceful, HorrorConfig c) {
		return inBoat && overworld && oceanBiome && depthBelow >= c.kraken().minDepth()
				&& !inGrace && !encounterNear && !creativeOrSpectator && !peaceful;
	}

	/**
	 * Whether it may come for this player as a swimmer. The waters are the same as for a boat.
	 *
	 * @param inOpenWater whether the player is in water with nothing but water between them and the open air
	 * @param aboard whether the player is in a boat, or is carried off. To ride anything else does not hide them
	 * @param depthBelowSurface blocks of water where the player is, below the one at the surface
	 */
	public static boolean mayTakeSwimmer(boolean inOpenWater, boolean aboard, boolean overworld, boolean oceanBiome,
			int depthBelowSurface, boolean inGrace, boolean encounterNear, boolean creativeOrSpectator,
			boolean peaceful, HorrorConfig c) {
		return inOpenWater && !aboard && mayCome(true, overworld, oceanBiome, depthBelowSurface, inGrace, encounterNear,
				creativeOrSpectator, peaceful, c);
	}

	/**
	 * How fast the time runs until it finds a swimmer, as a share of how fast it does at the surface. It looks up from
	 * below, and sees those who swim against the sky. The farther down they are, the less they stand out.
	 *
	 * @param eyesBelowSurface how far under the surface their eyes are, in blocks. Less than 0 if they are out of it
	 */
	public static double searchRate(double eyesBelowSurface, HorrorConfig c) {
		double down = (eyesBelowSurface - AT_THE_SURFACE) / (c.kraken().silhouetteDepth() - AT_THE_SURFACE);
		return c.kraken().deepSwimRate() + (1 - c.kraken().deepSwimRate()) * (1 - Math.clamp(down, 0, 1));
	}
}
