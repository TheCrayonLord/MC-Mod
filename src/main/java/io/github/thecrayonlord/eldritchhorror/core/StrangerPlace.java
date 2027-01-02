package io.github.thecrayonlord.eldritchhorror.core;

/** What the land around a player is like, which decides the skin that the tall stranger shows them. */
public enum StrangerPlace {
	WATER,
	FOREST,
	ELSEWHERE;

	/** Water wins over forest. {@code wetLand} is land that counts as water wherever one stands in it, as a swamp does. */
	public static StrangerPlace of(boolean nearWater, boolean wetLand, boolean rain, boolean forest) {
		if (nearWater || wetLand || rain) {
			return WATER;
		}
		return forest ? FOREST : ELSEWHERE;
	}
}
