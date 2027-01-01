package io.github.thecrayonlord.eldritchhorror.core;

/** When the kraken may come for a boat or for a swimmer. It is not held back by stage. */
public final class KrakenRules {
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
		return inBoat && overworld && oceanBiome && depthBelow >= c.krakenMinDepth()
				&& !inGrace && !encounterNear && !creativeOrSpectator && !peaceful;
	}

	/**
	 * Whether it may come for this player as a swimmer. The waters are the same as for a boat.
	 *
	 * @param inOpenWater whether the player is in water with nothing but water between them and the open air
	 * @param riding whether the player is in or on anything, or is carried off
	 * @param depthBelowSurface blocks of water where the player is, below the one at the surface
	 * @param feetBelowSurface how far under the surface their feet are, in blocks
	 */
	public static boolean mayTakeSwimmer(boolean inOpenWater, boolean riding, boolean overworld, boolean oceanBiome,
			int depthBelowSurface, double feetBelowSurface, boolean inGrace, boolean encounterNear,
			boolean creativeOrSpectator, boolean peaceful, HorrorConfig c) {
		return inOpenWater && !riding && !isTooDeep(feetBelowSurface, c)
				&& mayCome(true, overworld, oceanBiome, depthBelowSurface, inGrace, encounterNear, creativeOrSpectator,
						peaceful, c);
	}

	/** Whether a player is too far down for it. It takes what swims at the top, and no one who looks about on the sea bed. */
	public static boolean isTooDeep(double feetBelowSurface, HorrorConfig c) {
		return feetBelowSurface > c.krakenPullDepth();
	}
}
