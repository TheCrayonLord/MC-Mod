package io.github.thecrayonlord.eldritchhorror.core;

/** What about a player's surroundings bears on their sanity. Outdoors means under open sky. */
public record SanityInputs(boolean night, boolean outdoors, boolean underground, int lightLevel,
		boolean seeingHorror) {
}
