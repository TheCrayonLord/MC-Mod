package io.github.thecrayonlord.eldritchhorror.core;

/** Which stage a night count has earned, and when a player moves up to it. */
public final class StageRules {
	/** A player's stage after dusk, and whether this night is the omen before the next one. */
	public record Advance(int stage, boolean omenPending) {
	}

	private StageRules() {
	}

	/** The stage, counted from 1, that a night count has reached. */
	public static int stageFor(double count, HorrorConfig c) {
		int stage = 1;
		for (int threshold : c.nights().stageThresholds()) {
			if (count >= threshold) {
				stage++;
			}
		}
		return stage;
	}

	/**
	 * Applies one dusk. A stage is never entered without an omen night first, never more than
	 * one at a time, and nothing changes while the player is away from the surface.
	 */
	public static Advance atDusk(int currentStage, boolean omenPending, double count, boolean onSurface,
			HorrorConfig c) {
		if (onSurface) {
			if (omenPending) {
				return new Advance(currentStage + 1, false);
			}
			if (stageFor(count, c) > currentStage) {
				return new Advance(currentStage, true);
			}
		}
		return new Advance(currentStage, omenPending);
	}
}
