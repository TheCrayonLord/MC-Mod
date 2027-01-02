package io.github.thecrayonlord.eldritchhorror.core;

/** Whom a night-gaunt may take, how many come, and when one gives up. */
public final class GauntRules {
	private static final int TICKS_PER_SECOND = 20;

	private GauntRules() {
	}

	/** Whether a night-gaunt may swoop at a player. The group's stage is the lowest among those close together. */
	public static boolean mayTake(int groupStage, boolean night, boolean overworld, boolean openSky,
			boolean eyesUnderWater, boolean asleep, boolean gliding, boolean creativeOrSpectator, boolean alreadyCarried,
			boolean recentlyCarried, boolean nearLantern, boolean screecherVisitNear, boolean peaceful, HorrorConfig c) {
		return groupStage >= c.gaunt().fromStage() && night && overworld && openSky && !eyesUnderWater
				&& !asleep && !gliding && !creativeOrSpectator && !alreadyCarried && !recentlyCarried && !nearLantern
				&& !screecherVisitNear && !peaceful;
	}

	public static int howMany(int groupStage, HorrorConfig c) {
		return groupStage >= c.gaunt().pairFromStage() ? 2 : 1;
	}

	public static boolean givesUp(int ticksWithoutATarget, boolean dawn, HorrorConfig c) {
		return dawn || ticksWithoutATarget >= c.gaunt().patienceSeconds() * TICKS_PER_SECOND;
	}
}
