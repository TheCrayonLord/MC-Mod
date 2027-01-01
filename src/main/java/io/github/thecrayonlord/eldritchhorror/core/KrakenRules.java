package io.github.thecrayonlord.eldritchhorror.core;

/** When the kraken may come for a boat. It is not held back by stage. */
public final class KrakenRules {
	private KrakenRules() {
	}

	/**
	 * Whether an encounter may begin for this player.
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
}
