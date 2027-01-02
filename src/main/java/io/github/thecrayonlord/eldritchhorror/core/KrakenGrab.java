package io.github.thecrayonlord.eldritchhorror.core;

import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.Phase;

/**
 * The course of the kraken's taking one swimmer: something stirs below them, then a tentacle rises and holds them,
 * and then grips them, which is to say that it pulls them to its beak and bites them there until it is cut or they die.
 */
public final class KrakenGrab {
	private static final int TICKS_PER_SECOND = 20;
	/**
	 * For how many ticks a swimmer may leap out of the water, or cross a reef, without being rid of it. Also for how long
	 * it waits for one under a roof once the warning is over.
	 */
	static final int TICKS_ASIDE = 20;

	/** What a swimmer is in while it stirs below them. */
	public enum Waters {
		/** Deep water under the open sky, where it takes them. */
		OPEN,
		/** Deep water with something over it. It has no way to them there, but they have not got away either. */
		COVERED,
		/** Shallow water, or none. This is the way to be rid of it. */
		SHALLOW
	}

	public enum End {
		NONE, SHALLOWS, CUT,
		/** It did not come after all, or was sent away. It never lets go by itself. */
		LET_GO,
		SWIMMER_GONE
	}

	/**
	 * @param ticksInPhase ticks since the phase began
	 * @param ticksAside ticks for which the swimmer has been out of deep water, while it stirs
	 * @param ticksAtBeak ticks for which the swimmer has been within reach of the beak, since it gripped them
	 * @param bitten whether they are bitten in this tick
	 * @param end why it ended, or {@code NONE} while it goes on
	 */
	public record State(Phase phase, int ticksInPhase, int ticksAside, int ticksAtBeak, boolean bitten, End end) {
	}

	private KrakenGrab() {
	}

	/** At the start of a phase. */
	public static State at(Phase phase) {
		return new State(phase, 0, 0, 0, false, End.NONE);
	}

	public static State ended(End end) {
		return new State(Phase.ENDED, 0, 0, 0, false, end);
	}

	/**
	 * The state one tick on.
	 *
	 * @param swimmerThere false once they are dead or gone, or in a boat before it holds them. That there is no water round them is
	 *     not enough
	 * @param waters what they swim in. Once it has hold of them this changes nothing
	 * @param atBeak whether its beak can reach them
	 */
	public static State next(State s, boolean swimmerThere, Waters waters, boolean tentacleCut, boolean atBeak,
			HorrorConfig c) {
		if (s.phase() == Phase.ENDED) {
			return s;
		}
		if (!swimmerThere) {
			return ended(End.SWIMMER_GONE);
		}
		int ticks = s.ticksInPhase() + 1;
		if (s.phase() == Phase.STIRRING) {
			int aside = waters == Waters.SHALLOW ? s.ticksAside() + 1 : 0;
			if (aside > TICKS_ASIDE) {
				return ended(End.SHALLOWS);
			}
			int warning = c.kraken().stirSeconds() * TICKS_PER_SECOND;
			if (waters == Waters.COVERED && ticks >= warning + TICKS_ASIDE) {
				return ended(End.LET_GO);
			}
			// It takes nobody who is out of open water just then, but waits for them.
			return waters == Waters.OPEN && ticks >= warning
					? at(Phase.RISING) : new State(Phase.STIRRING, ticks, aside, 0, false, End.NONE);
		}
		if (tentacleCut) {
			return ended(End.CUT);
		}
		if (s.phase() == Phase.RISING) {
			return ticks >= c.kraken().riseSeconds() * TICKS_PER_SECOND
					? at(Phase.GRIPPING) : new State(Phase.RISING, ticks, 0, 0, false, End.NONE);
		}
		int ticksAtBeak = s.ticksAtBeak() + (atBeak ? 1 : 0);
		return new State(Phase.GRIPPING, ticks, 0, ticksAtBeak, atBeak && ticksAtBeak % biteTicks(c) == 0, End.NONE);
	}

	/** Ticks from one bite to the next. */
	public static int biteTicks(HorrorConfig c) {
		return Math.max(1, (int) Math.round(c.kraken().biteSeconds() * TICKS_PER_SECOND));
	}
}
