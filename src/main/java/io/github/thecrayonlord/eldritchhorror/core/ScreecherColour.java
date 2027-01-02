package io.github.thecrayonlord.eldritchhorror.core;

import java.util.Locale;

/** How a screecher is coloured, which goes by the land where it appears. */
public enum ScreecherColour {
	BONE_GREY,
	ASH_BLACK,
	GRAVE_PALE;

	/** For one that appears in land that is cold, or dark, or both, or neither. */
	public static ScreecherColour of(boolean cold, boolean dark) {
		if (cold) {
			return GRAVE_PALE;
		}
		return dark ? ASH_BLACK : BONE_GREY;
	}

	/** The one with this ordinal, or bone-grey if there is none. */
	public static ScreecherColour byId(int id) {
		return id >= 0 && id < values().length ? values()[id] : BONE_GREY;
	}

	/** The name of its texture, in {@code textures/entity}. */
	public String textureName() {
		return "screecher_" + name().toLowerCase(Locale.ROOT);
	}
}
