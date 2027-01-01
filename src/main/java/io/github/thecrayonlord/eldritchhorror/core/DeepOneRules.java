package io.github.thecrayonlord.eldritchhorror.core;

/** Who may be raided by Deep Ones, how many come, what killing them brings, and when one turns back. */
public final class DeepOneRules {
	/* However large the grudge, the wait keeps at least one part in this many. */
	private static final int SHORTEST_WAIT_DIVISOR = 5;

	private DeepOneRules() {
	}

	/** Whether a raid may come for a player. The group's stage is the lowest among those close together. */
	public static boolean mayRaid(int groupStage, boolean night, boolean overworld, boolean nearShore,
			boolean creativeOrSpectator, boolean asleep, boolean carried, boolean screecherVisitNear, boolean peaceful,
			HorrorConfig c) {
		return groupStage >= c.deepOneFromStage() && night && overworld && nearShore && !creativeOrSpectator
				&& !asleep && !carried && !screecherVisitNear && !peaceful;
	}

	/** How many come in one raid. The random number is from 0 up to, but not including, 1. */
	public static int groupSize(int groupStage, int grudge, double random01, HorrorConfig c) {
		boolean raid = groupStage >= c.deepOneRaidFromStage();
		int min = raid ? c.deepOneRaidMin() : c.deepOneGroupMin();
		int max = raid ? c.deepOneRaidMax() : c.deepOneGroupMax();
		int size = min + (int) (random01 * (max - min + 1));
		return Math.min(size + Math.min(grudge, c.deepOneGrudgeMax()), c.deepOneMaxNearPlayer());
	}

	/** The wait, in ticks, for the next raid on a player with this grudge. */
	public static int wait(int baseTicks, int grudge, HorrorConfig c) {
		// Compared before it is narrowed to an int, which a huge grudge would otherwise overflow.
		long shortened = Math.round(baseTicks * (1 - c.deepOneGrudgeHaste() * grudge));
		return (int) Math.max(shortened, Math.ceilDiv(baseTicks, SHORTEST_WAIT_DIVISOR));
	}

	public static int grudgeAfterKill(int grudge, HorrorConfig c) {
		return Math.min(grudge + c.deepOneGrudgePerKill(), c.deepOneGrudgeMax());
	}

	public static int grudgeAfterNight(int grudge, boolean killedThisNight) {
		return killedThisNight ? grudge : Math.max(grudge - 1, 0);
	}

	/** Whether a Deep One gives up and returns to its water. */
	public static boolean turnsBack(double distanceFromWater, boolean dawn, boolean hasTarget, HorrorConfig c) {
		return dawn || distanceFromWater > c.deepOneLandRange() || !hasTarget;
	}
}
