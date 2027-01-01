package io.github.thecrayonlord.eldritchhorror.core;

/** Which of its three forms the stranger takes for a sighting. */
public enum StrangerForm {
	HAT_AND_COAT(1.9),
	ALMOST_VILLAGER(1.9),
	TALL_PALE(2.9);

	private final double height;

	StrangerForm(double height) {
		this.height = height;
	}

	/** How tall it stands, in blocks. */
	public double height() {
		return height;
	}

	/** Night and a low mind come first, then dusk or a village. */
	public static StrangerForm choose(boolean night, boolean dusk, boolean nearVillage, int sanityTier,
			HorrorConfig c) {
		if (night || sanityTier >= c.strangerLowSanityTier()) {
			return TALL_PALE;
		}
		return dusk || nearVillage ? ALMOST_VILLAGER : HAT_AND_COAT;
	}
}
