package io.github.thecrayonlord.eldritchhorror.core;

import static io.github.thecrayonlord.eldritchhorror.core.StrangerSighting.Phase.GONE;
import static io.github.thecrayonlord.eldritchhorror.core.StrangerSighting.Phase.PEEKING;
import static io.github.thecrayonlord.eldritchhorror.core.StrangerSighting.Phase.SLIPPING;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StrangerSightingTest {
	private final HorrorConfig config = HorrorConfig.defaults();
	private final double far = config.stranger().slipDistance() + 1;
	private final int lifetime = config.stranger().lifetimeSeconds() * 20;
	private final int windowLifetime = config.stranger().windowLifetimeSeconds() * 20;

	/** A sighting behind cover with nothing wrong with it. */
	private StrangerSighting.Phase next(StrangerSighting.Phase now, int ticksInPhase, double distance) {
		return StrangerSighting.next(now, ticksInPhase, distance, true, false, false, false, 0, config);
	}

	@Test
	void keepsPeekingWhileThePlayerStaysAway() {
		assertEquals(PEEKING, next(PEEKING, 1000, far));
	}

	@Test
	void goesWithItsViewer() {
		for (StrangerSighting.Phase phase : StrangerSighting.Phase.values()) {
			assertEquals(GONE, StrangerSighting.next(phase, 0, far, true, false, false, true, 0, config), phase.name());
		}
	}

	@Test
	void goesWhenItsCoverIsBroken() {
		for (StrangerSighting.Phase phase : StrangerSighting.Phase.values()) {
			assertEquals(GONE, StrangerSighting.next(phase, 0, far, false, false, false, false, 0, config), phase.name());
		}
	}

	@Test
	void goesAtTheEndOfItsLifetime() {
		assertEquals(PEEKING, StrangerSighting.next(PEEKING, 0, far, true, false, false, false, lifetime - 1, config));
		for (StrangerSighting.Phase phase : StrangerSighting.Phase.values()) {
			assertEquals(GONE, StrangerSighting.next(phase, 0, far, true, false, false, false, lifetime, config),
					phase.name());
		}
	}

	@Test
	void slipsWhenThePlayerComesNear() {
		assertEquals(SLIPPING, next(PEEKING, 0, config.stranger().slipDistance()));
		assertEquals(SLIPPING, next(PEEKING, 0, config.stranger().vanishDistance() + 0.1));
	}

	@Test
	void slipsWhenItsCoveredSideComesIntoView() {
		assertEquals(SLIPPING, StrangerSighting.next(PEEKING, 0, far, true, true, false, false, 0, config));
		assertEquals(SLIPPING, StrangerSighting.next(SLIPPING, 1, far, true, true, false, false, 0, config));
		assertEquals(GONE, StrangerSighting.next(GONE, 0, far, true, true, false, false, 0, config));
	}

	@Test
	void goesAtOnceWhenThePlayerIsBesideIt() {
		for (StrangerSighting.Phase phase : StrangerSighting.Phase.values()) {
			assertEquals(GONE, next(phase, 0, config.stranger().vanishDistance()), phase.name());
			assertEquals(GONE, next(phase, 0, 0), phase.name());
		}
	}

	@Test
	void slippingEndsAfterTheSlipTime() {
		assertEquals(SLIPPING, next(SLIPPING, config.stranger().slipTicks() - 1, far));
		assertEquals(GONE, next(SLIPPING, config.stranger().slipTicks(), far));
	}

	@Test
	void slippingEndsAtOnceIfTheHidingSpotIsInView() {
		assertEquals(GONE, StrangerSighting.next(SLIPPING, 0, far, true, false, true, false, 0, config));
		assertEquals(PEEKING, StrangerSighting.next(PEEKING, 0, far, true, false, true, false, 0, config));
	}

	@Test
	void aSlipWatchedToTheEndStillEndsAtTheSlipTime() {
		StrangerSighting.Phase phase = next(PEEKING, 0, 10);
		int ticks = 0;
		while (phase == SLIPPING) {
			phase = next(phase, ++ticks, 10);
		}
		assertEquals(GONE, phase);
		assertEquals(config.stranger().slipTicks(), ticks);
	}

	@Test
	void goneStaysGone() {
		assertEquals(GONE, next(GONE, 0, far));
	}

	/** A sighting at a window that stands, whose viewer is there. */
	private StrangerSighting.Phase atWindow(int age, double distance, boolean inView, boolean wasSeen) {
		return StrangerSighting.nextAtWindow(age, distance, true, inView, wasSeen, false, config);
	}

	@Test
	void staysAtTheWindowUntilSeen() {
		double near = config.stranger().windowVanishDistance() + 0.1;
		assertEquals(PEEKING, atWindow(0, near, false, false));
		assertEquals(PEEKING, atWindow(0, near, true, false));
		assertEquals(PEEKING, atWindow(0, near, true, true));
	}

	@Test
	void leavesTheWindowWithItsViewer() {
		assertEquals(GONE, StrangerSighting.nextAtWindow(0, 8, true, true, false, true, config));
	}

	@Test
	void leavesTheWindowWhenItIsBroken() {
		assertEquals(GONE, StrangerSighting.nextAtWindow(0, 8, false, true, false, false, config));
	}

	@Test
	void leavesTheWindowWhenThePlayerComesNear() {
		assertEquals(GONE, atWindow(0, config.stranger().windowVanishDistance(), true, true));
	}

	@Test
	void leavesTheWindowOnceSeenAndLookedAwayFrom() {
		assertEquals(GONE, atWindow(0, 8, false, true));
	}

	@Test
	void leavesTheWindowAtTheEndOfItsLifetime() {
		assertEquals(PEEKING, atWindow(windowLifetime - 1, 8, false, false));
		assertEquals(GONE, atWindow(windowLifetime, 8, false, false));
	}
}
