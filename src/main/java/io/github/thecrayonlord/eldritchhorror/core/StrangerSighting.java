package io.github.thecrayonlord.eldritchhorror.core;

/** The course of one sighting of the stranger: it peeks, slips out of sight, and is gone. */
public final class StrangerSighting {
	private static final int TICKS_PER_SECOND = 20;

	public enum Phase {
		PEEKING,
		SLIPPING,
		GONE
	}

	private StrangerSighting() {
	}

	/**
	 * The phase of a sighting behind cover. {@code distance} is from the viewer to the stranger, and
	 * {@code age} is the ticks since it appeared. {@code bodyExposed} is whether the viewer sees the side
	 * of it that the cover should hide.
	 */
	public static Phase next(Phase now, int ticksInPhase, double distance, boolean coverStands,
			boolean bodyExposed, boolean hideSpotInView, boolean viewerGone, int age, HorrorConfig c) {
		if (viewerGone || !coverStands || distance <= c.stranger().vanishDistance()
				|| age >= c.stranger().lifetimeSeconds() * TICKS_PER_SECOND) {
			return Phase.GONE;
		}
		return switch (now) {
			case PEEKING -> bodyExposed || distance <= c.stranger().slipDistance() ? Phase.SLIPPING : Phase.PEEKING;
			// A player who can see where it is going would see it standing in the open.
			case SLIPPING -> hideSpotInView || ticksInPhase >= c.stranger().slipTicks() ? Phase.GONE : Phase.SLIPPING;
			case GONE -> Phase.GONE;
		};
	}

	/**
	 * The phase of a sighting at a window, where there is no slip. {@code wasSeen} is whether the viewer
	 * has had it in view before, and {@code inView} whether they have now.
	 */
	public static Phase nextAtWindow(int age, double distance, boolean windowStands, boolean inView,
			boolean wasSeen, boolean viewerGone, HorrorConfig c) {
		boolean gone = viewerGone
				|| !windowStands
				|| distance <= c.stranger().windowVanishDistance()
				|| wasSeen && !inView
				|| age >= c.stranger().windowLifetimeSeconds() * TICKS_PER_SECOND;
		return gone ? Phase.GONE : Phase.PEEKING;
	}
}
