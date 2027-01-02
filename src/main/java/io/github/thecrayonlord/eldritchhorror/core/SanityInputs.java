package io.github.thecrayonlord.eldritchhorror.core;

/**
 * What about a player's surroundings bears on their sanity. Outdoors means under open sky, and elsewhere in another
 * dimension than the Overworld, whose sky and clock are the ones that count.
 */
public record SanityInputs(boolean night, boolean outdoors, boolean underground, int lightLevel,
		boolean seeingHorror, boolean elsewhere) {
}
