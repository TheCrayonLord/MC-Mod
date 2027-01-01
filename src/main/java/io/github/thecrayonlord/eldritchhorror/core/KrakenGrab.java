package io.github.thecrayonlord.eldritchhorror.core;

import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.Phase;

/**
 * The course of the kraken's taking one swimmer: something stirs below them, then a tentacle rises and holds them,
 * and then grips them, which is to say that it pulls them down and keeps them there until it is cut or lets go.
 */
public final class KrakenGrab {
	private static final int TICKS_PER_SECOND = 20;
	/** For how many ticks a swimmer may leap out of the water, or cross a reef, without being rid of it. */
	static final int TICKS_ASIDE = 20;

	public enum End {
		NONE, SHALLOWS, CUT, LET_GO, SWIMMER_GONE
	}

	/**
	 * @param ticksInPhase ticks since the phase began
	 * @param ticksAside ticks for which the swimmer has been out of deep water, while it stirs
	 * @param end why it ended, or {@code NONE} while it goes on
	 */
	public record State(Phase phase, int ticksInPhase, int ticksAside, End end) {
	}

	private KrakenGrab() {
	}

	/** At the start of a phase. */
	public static State at(Phase phase) {
		return new State(phase, 0, 0, End.NONE);
	}

	public static State ended(End end) {
		return new State(Phase.ENDED, 0, 0, end);
	}

	/**
	 * The state one tick on.
	 *
	 * @param swimmerThere false once they are dead, gone, or out of the water in some way not their own doing
	 * @param inDeepWater whether they swim where it comes, and not too far down. Once it has hold of them this changes
	 *                    nothing
	 * @param outOfAir whether their air has run out. It lets go then, before they begin to drown
	 */
	public static State next(State s, boolean swimmerThere, boolean inDeepWater, boolean tentacleCut,
			boolean outOfAir, HorrorConfig c) {
		if (s.phase() == Phase.ENDED) {
			return s;
		}
		if (!swimmerThere) {
			return ended(End.SWIMMER_GONE);
		}
		int ticks = s.ticksInPhase() + 1;
		if (s.phase() == Phase.STIRRING) {
			int aside = inDeepWater ? 0 : s.ticksAside() + 1;
			if (aside > TICKS_ASIDE) {
				return ended(End.SHALLOWS);
			}
			// It takes nobody who is out of deep water just then, but waits for them.
			return inDeepWater && ticks >= c.krakenStirSeconds() * TICKS_PER_SECOND
					? at(Phase.RISING) : new State(Phase.STIRRING, ticks, aside, End.NONE);
		}
		if (tentacleCut) {
			return ended(End.CUT);
		}
		if (outOfAir) {
			return ended(End.LET_GO);
		}
		if (s.phase() == Phase.RISING) {
			return ticks >= c.krakenRiseSeconds() * TICKS_PER_SECOND
					? at(Phase.GRIPPING) : new State(Phase.RISING, ticks, 0, End.NONE);
		}
		return ticks >= c.krakenHoldSeconds() * TICKS_PER_SECOND
				? ended(End.LET_GO) : new State(Phase.GRIPPING, ticks, 0, End.NONE);
	}

	/**
	 * How low a swimmer is pulled, as the height of their feet. Nobody is pulled into the floor, and nobody up.
	 *
	 * @param feet where their feet are
	 * @param floor the top of the floor below them
	 */
	public static double bottom(double feet, double surface, double floor, HorrorConfig c) {
		return Math.min(feet, Math.max(surface - c.krakenPullDepth(), floor + 1));
	}
}
