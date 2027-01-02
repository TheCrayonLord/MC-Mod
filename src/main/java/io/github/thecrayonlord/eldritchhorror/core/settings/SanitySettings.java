package io.github.thecrayonlord.eldritchhorror.core.settings;

import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.notNegative;
import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.positive;

/**
 * The sanity scale and what moves it. Drain and restore rates are sanity points per minute,
 * except {@code restoreSleep}, which is per sleep.
 */
public record SanitySettings(
		double sanityMax,
		double tier1Below,
		double tier2Below,
		double tier3Below,
		double drainNightOutdoors,
		double drainDarkUnderground,
		double drainSeeingHorror,
		double restoreDaylight,
		double restoreFirelight,
		double restoreSleep,
		int darkLightLevel,
		int fireLightLevel) {

	private static final int MAX_LIGHT_LEVEL = 15;

	public static SanitySettings defaults() {
		return new SanitySettings(100, 70, 40, 20, 1.5, 1.0, 6.0, 0.6, 0.5, 35, 7, 12);
	}

	/** These settings with every unusable value replaced by its default. */
	public SanitySettings sanitized() {
		SanitySettings d = defaults();

		double max = positive(sanityMax, d.sanityMax);
		double tier1 = positive(tier1Below, d.tier1Below);
		double tier2 = positive(tier2Below, d.tier2Below);
		double tier3 = positive(tier3Below, d.tier3Below);
		boolean tiersOutOfOrder = !(max > tier1 && tier1 > tier2 && tier2 > tier3);

		return new SanitySettings(
				tiersOutOfOrder ? d.sanityMax : max,
				tiersOutOfOrder ? d.tier1Below : tier1,
				tiersOutOfOrder ? d.tier2Below : tier2,
				tiersOutOfOrder ? d.tier3Below : tier3,
				notNegative(drainNightOutdoors, d.drainNightOutdoors),
				notNegative(drainDarkUnderground, d.drainDarkUnderground),
				notNegative(drainSeeingHorror, d.drainSeeingHorror),
				notNegative(restoreDaylight, d.restoreDaylight),
				notNegative(restoreFirelight, d.restoreFirelight),
				notNegative(restoreSleep, d.restoreSleep),
				lightLevel(darkLightLevel, d.darkLightLevel),
				lightLevel(fireLightLevel, d.fireLightLevel));
	}

	private static int lightLevel(int value, int fallback) {
		return value >= 0 && value <= MAX_LIGHT_LEVEL ? value : fallback;
	}
}
