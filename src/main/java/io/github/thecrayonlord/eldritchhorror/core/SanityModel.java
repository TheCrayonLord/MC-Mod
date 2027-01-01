package io.github.thecrayonlord.eldritchhorror.core;

/** How sanity falls and recovers, and how far gone each level of it is. */
public final class SanityModel {
	private SanityModel() {
	}

	/** Sanity after this many minutes in these surroundings. Everything that applies adds up. */
	public static double step(double sanity, SanityInputs in, double minutes, HorrorConfig c) {
		double perMinute = 0;
		if (in.night() && in.outdoors()) {
			perMinute -= c.drainNightOutdoors();
		}
		if (in.underground() && in.lightLevel() <= c.darkLightLevel()) {
			perMinute -= c.drainDarkUnderground();
		}
		if (in.seeingHorror()) {
			perMinute -= c.drainSeeingHorror();
		}
		if (!in.night() && in.outdoors()) {
			perMinute += c.restoreDaylight();
		}
		if (in.night() && in.lightLevel() >= c.fireLightLevel()) {
			perMinute += c.restoreFirelight();
		}
		return Math.clamp(sanity + perMinute * minutes, 0, c.sanityMax());
	}

	/** 0 for sound of mind, up to 3 for the worst. */
	public static int tier(double sanity, HorrorConfig c) {
		if (sanity < c.tier3Below()) {
			return 3;
		}
		if (sanity < c.tier2Below()) {
			return 2;
		}
		return sanity < c.tier1Below() ? 1 : 0;
	}
}
