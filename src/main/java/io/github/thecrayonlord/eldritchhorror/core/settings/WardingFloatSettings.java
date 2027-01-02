package io.github.thecrayonlord.eldritchhorror.core.settings;

import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.between;

/** What a warding float does against the kraken. */
public record WardingFloatSettings(
		/* How near to a boat with a warding float the kraken comes for nobody, in blocks, and how long one lasts at sea. */
		int radius,
		int minutes) {

	public static WardingFloatSettings defaults() {
		return new WardingFloatSettings(6, 20);
	}

	/** These settings with every unusable value replaced by its default. */
	public WardingFloatSettings sanitized() {
		WardingFloatSettings d = defaults();

		return new WardingFloatSettings(
				between(radius, 1, 32, d.radius),
				between(minutes, 1, 600, d.minutes));
	}
}
