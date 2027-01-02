package io.github.thecrayonlord.eldritchhorror.core;

import java.util.random.RandomGenerator;

/** When the screecher's next visit is due. */
public final class ScreecherSchedule {
	private ScreecherSchedule() {
	}

	/** The nights to wait for the first visit in a world. */
	public static int firstInterval(RandomGenerator rng, HorrorConfig c) {
		return nights(rng, c.screecher().firstVisitMinNights(), c.screecher().firstVisitMaxNights());
	}

	/** The nights to wait for a visit. They are fewer after a visit that was dodged. */
	public static int nextInterval(RandomGenerator rng, boolean lastVisitDodged, HorrorConfig c) {
		int nights = nights(rng, c.screecher().minNights(), c.screecher().maxNights());
		if (!lastVisitDodged) {
			return nights;
		}
		int shortened = (int) Math.ceil(nights * c.screecher().dodgedFactor());
		return Math.max(shortened, c.screecher().minNightsFloor());
	}

	private static int nights(RandomGenerator rng, int min, int max) {
		// Drawn as a long so that the largest possible maximum does not overflow.
		return (int) rng.nextLong(min, max + 1L);
	}
}
