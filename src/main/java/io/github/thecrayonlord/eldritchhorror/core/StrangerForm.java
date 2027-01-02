package io.github.thecrayonlord.eldritchhorror.core;

/** Which of its forms the stranger takes for a sighting. The last three are skins of one tall form. */
public enum StrangerForm {
	HAT_AND_COAT(1.9, 0.45),
	ALMOST_VILLAGER(1.9, 0.45),
	MOURNER(2.9, 0.4),
	BRANCH_CROWN(2.9, 0.4),
	STITCHED_HIDE(2.9, 0.4);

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

	/** Night and a low mind come first, and bring the tall form, whose skin goes by the place. Then come dusk or a village. */
	public static StrangerForm choose(boolean night, boolean dusk, boolean nearVillage, int sanityTier,
			StrangerPlace place, HorrorConfig c) {
		if (night || sanityTier >= c.stranger().lowSanityTier()) {
			return switch (place) {
				case WATER -> MOURNER;
				case FOREST -> BRANCH_CROWN;
				case ELSEWHERE -> STITCHED_HIDE;
			};
		}
		return dusk || nearVillage ? ALMOST_VILLAGER : HAT_AND_COAT;
	}
}
