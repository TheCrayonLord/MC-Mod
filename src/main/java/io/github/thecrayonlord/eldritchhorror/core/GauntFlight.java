package io.github.thecrayonlord.eldritchhorror.core;

/** The course of one carry: the night-gaunt climbs, flies off, comes down over safe ground and lets go. */
public final class GauntFlight {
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
		double distance = c.gaunt().carryMinDistance()
				+ random01ForDistance * (c.gaunt().carryMaxDistance() - c.gaunt().carryMinDistance());
		return new Plan(Math.cos(angle), Math.sin(angle), distance);
	}

	/**
	 * Whether it has found nowhere safe for so long that it should go back to where it took the player.
	 *
	 * @param outward how far it has flown, level, since it was last there
	 */
	public static boolean turnsBack(double outward, Plan plan, HorrorConfig c) {
		return outward > c.gaunt().carryTurnBackFactor() * plan.distance();
	}

	/**
	 * The phase of a carry. It never lets go over unsafe ground unless made to: it flies on until the ground is safe.
	 *
	 * @param heightAboveGround how high the player is carried above the ground directly below
	 * @param travelled how far it has flown, level, since it took the player
	 * @param safeBelow whether the player could be dropped here
	 * @param damageTaken how much damage it has taken during the carry; enough makes it let go wherever it is
	 */
	public static Phase next(Phase now, double heightAboveGround, double travelled, Plan plan, boolean safeBelow,
			double damageTaken, HorrorConfig c) {
		if (damageTaken >= c.gaunt().releaseDamage()) {
			return Phase.DROP;
		}
		return switch (now) {
			case CLIMB -> heightAboveGround >= c.gaunt().carryHeight() ? Phase.CRUISE : Phase.CLIMB;
			case CRUISE -> travelled >= plan.distance() && safeBelow ? Phase.DESCEND : Phase.CRUISE;
			case DESCEND -> {
				if (!safeBelow) {
					yield Phase.CRUISE;
				}
				yield heightAboveGround <= c.gaunt().dropHeight() ? Phase.DROP : Phase.DESCEND;
			}
			case DROP -> Phase.DROP;
		};
	}
}
