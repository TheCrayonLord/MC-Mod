package io.github.thecrayonlord.eldritchhorror.core.settings;

import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.MAX_RADIUS;
import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.MAX_RANGE;
import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.notNegative;
import static io.github.thecrayonlord.eldritchhorror.core.settings.Limits.positive;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** How the nights count, and the stages that they bring. */
public record NightSettings(
		/* Night counts at which stages 2 to 7 begin. */
		List<Integer> stageThresholds,
		double undergroundWeight,
		double otherDimensionWeight,
		int groupRadius,
		/* How far from the player, in blocks, an omen night reaches. */
		int omenRadius,
		/* How strong the effects of night are in the Nether and the End, next to those in the Overworld. */
		double otherDimensionNightRate) {

	private static final int STAGE_THRESHOLD_COUNT = 6;
	static final int MAX_STAGE = STAGE_THRESHOLD_COUNT + 1;

	public NightSettings {
		if (stageThresholds != null) {
			stageThresholds = Collections.unmodifiableList(new ArrayList<>(stageThresholds));
		}
	}

	public static NightSettings defaults() {
		return new NightSettings(List.of(5, 10, 20, 35, 50, 75), 0.25, 0.25, 128, 32, 0.25);
	}

	/** These settings with every unusable value replaced by its default. */
	public NightSettings sanitized() {
		NightSettings d = defaults();

		return new NightSettings(
				ascending(stageThresholds) ? stageThresholds : d.stageThresholds,
				notNegative(undergroundWeight, d.undergroundWeight),
				notNegative(otherDimensionWeight, d.otherDimensionWeight),
				positive(groupRadius, MAX_RADIUS, d.groupRadius),
				positive(omenRadius, MAX_RANGE, d.omenRadius),
				notNegative(otherDimensionNightRate, 1, d.otherDimensionNightRate));
	}

	private static boolean ascending(List<Integer> thresholds) {
		if (thresholds == null || thresholds.size() != STAGE_THRESHOLD_COUNT) {
			return false;
		}
		int previous = 0;
		for (Integer threshold : thresholds) {
			if (threshold == null || threshold <= previous) {
				return false;
			}
			previous = threshold;
		}
		return true;
	}
}
