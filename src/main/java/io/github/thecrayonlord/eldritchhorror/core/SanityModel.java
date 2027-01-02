package io.github.thecrayonlord.eldritchhorror.core;

/** How sanity falls and recovers, and how far gone each level of it is. */
public final class SanityModel {
	private SanityModel() {
	}

	/** Sanity after this many minutes in these surroundings. Everything that applies adds up. */
	public static double step(double sanity, SanityInputs in, double minutes, HorrorConfig c) {
		double perMinute = 0;
		if (in.outdoors() || in.elsewhere()) {
			perMinute -= c.sanity().drainNightOutdoors() * nightRate(in.night(), in.elsewhere(), c);
		}
		if (in.underground() && in.lightLevel() <= c.sanity().darkLightLevel()) {
			perMinute -= c.sanity().drainDarkUnderground();
		}
		if (in.seeingHorror()) {
			perMinute -= c.sanity().drainSeeingHorror();
		}
		if (!in.night() && in.outdoors()) {
			perMinute += c.sanity().restoreDaylight();
		}
		if (in.night() && in.lightLevel() >= c.sanity().fireLightLevel()) {
			perMinute += c.sanity().restoreFirelight();
		}
		return Math.clamp(sanity + perMinute * minutes, 0, c.sanity().sanityMax());
	}

	/** How strong the effects of night are, from 0 by day to 1 by night in the Overworld. */
	public static double nightRate(boolean night, boolean elsewhere, HorrorConfig c) {
		if (!night) {
			return 0;
		}
		return elsewhere ? c.nights().otherDimensionNightRate() : 1;
	}

	/** 0 for sound of mind, up to 3 for the worst. */
	public static int tier(double sanity, HorrorConfig c) {
		if (sanity < c.sanity().tier3Below()) {
			return 3;
		}
		if (sanity < c.sanity().tier2Below()) {
			return 2;
		}
		return sanity < c.sanity().tier1Below() ? 1 : 0;
	}
}
