package io.github.thecrayonlord.eldritchhorror.core;

import java.util.random.RandomGenerator;

/** When the screecher's next visit is due. */
public final class ScreecherSchedule {
	private ScreecherSchedule() {
	}

	/** The nights to wait for a visit. They are fewer after a visit that was dodged. */
	public static int nextInterval(RandomGenerator rng, boolean lastVisitDodged, HorrorConfig c) {
		// Drawn as a long so that the largest possible maximum does not overflow.
		int nights = (int) rng.nextLong(c.screecherMinNights(), c.screecherMaxNights() + 1L);
		if (!lastVisitDodged) {
			return nights;
		}
		int shortened = (int) Math.ceil(nights * c.screecherDodgedFactor());
		return Math.max(shortened, c.screecherMinNightsFloor());
	}
}
