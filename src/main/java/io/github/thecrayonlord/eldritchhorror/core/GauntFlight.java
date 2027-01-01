package io.github.thecrayonlord.eldritchhorror.core;

/** The course of one carry: the night-gaunt climbs, flies off, comes down over safe ground and lets go. */
public final class GauntFlight {
	private static final int TICKS_PER_SECOND = 20;

	public enum Phase {
		CLIMB, CRUISE, DESCEND, DROP
	}

	/**
	 * Where a carry is going.
	 *
	 * @param dirX with {@code dirZ}, the level direction that it flies in, one long
	 * @param distance how far it flies before it looks to come down, in blocks
	 */
	public record Plan(double dirX, double dirZ, double distance) {
	}

	private GauntFlight() {
	}

	/** A course chosen by two random numbers from 0 to 1. */
	public static Plan plan(double random01ForAngle, double random01ForDistance, HorrorConfig c) {
		double angle = random01ForAngle * 2 * Math.PI;
		double distance = c.gauntCarryMinDistance()
				+ random01ForDistance * (c.gauntCarryMaxDistance() - c.gauntCarryMinDistance());
		return new Plan(Math.cos(angle), Math.sin(angle), distance);
	}

	/**
	 * The phase of a carry.
	 *
	 * @param heightAboveGround how high the player is carried above the ground directly below
	 * @param travelled how far it has flown, level, since it took the player
	 * @param safeBelow whether the player could be dropped here
	 * @param ticksSearching how long it has cruised, having gone far enough, with no safe ground below. The caller
	 *                       keeps this count for the whole carry: once it reaches the search time the night-gaunt
	 *                       comes down wherever it is, and does not turn back to look again.
	 * @param damageTaken how much damage it has taken during the carry
	 */
	public static Phase next(Phase now, double heightAboveGround, double travelled, Plan plan, boolean safeBelow,
			int ticksSearching, double damageTaken, HorrorConfig c) {
		if (damageTaken >= c.gauntReleaseDamage()) {
			return Phase.DROP;
		}
		boolean searchOver = ticksSearching >= c.gauntDropSearchSeconds() * TICKS_PER_SECOND;
		return switch (now) {
			case CLIMB -> heightAboveGround >= c.gauntCarryHeight() ? Phase.CRUISE : Phase.CLIMB;
			case CRUISE -> travelled >= plan.distance() && (safeBelow || searchOver) ? Phase.DESCEND : Phase.CRUISE;
			case DESCEND -> {
				if (!safeBelow && !searchOver) {
					yield Phase.CRUISE;
				}
				yield heightAboveGround <= c.gauntDropHeight() ? Phase.DROP : Phase.DESCEND;
			}
			case DROP -> Phase.DROP;
		};
	}
}
