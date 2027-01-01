package io.github.thecrayonlord.eldritchhorror.core;

/** Which of its three forms the stranger takes for a sighting. */
public enum StrangerForm {
	HAT_AND_COAT,
	ALMOST_VILLAGER,
	TALL_PALE;

	/** Night and a low mind come first, then dusk or a village. */
	public static StrangerForm choose(boolean night, boolean dusk, boolean nearVillage, int sanityTier,
			HorrorConfig c) {
		if (night || sanityTier >= c.strangerLowSanityTier()) {
			return TALL_PALE;
		}
		return dusk || nearVillage ? ALMOST_VILLAGER : HAT_AND_COAT;
	}
}
