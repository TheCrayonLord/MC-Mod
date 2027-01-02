package io.github.thecrayonlord.eldritchhorror.core;

/** Which of its three forms the stranger takes for a sighting. */
public enum StrangerForm {
	HAT_AND_COAT(1.9, 0.45),
	ALMOST_VILLAGER(1.9, 0.45),
	TALL_PALE(2.9, 0.4);

	private final double height;
	private final double halfWidth;

	StrangerForm(double height, double halfWidth) {
		this.height = height;
		this.halfWidth = halfWidth;
	}

	/** How tall it stands, in blocks. */
	public double height() {
		return height;
	}

	/** How far it reaches to either side of its middle at its widest, a hat brim or an arm, in blocks. */
	public double halfWidth() {
		return halfWidth;
	}

	/** Night and a low mind come first, then dusk or a village. */
	public static StrangerForm choose(boolean night, boolean dusk, boolean nearVillage, int sanityTier,
			HorrorConfig c) {
		if (night || sanityTier >= c.stranger().lowSanityTier()) {
			return TALL_PALE;
		}
		return dusk || nearVillage ? ALMOST_VILLAGER : HAT_AND_COAT;
	}
}
