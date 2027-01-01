package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class NightTallyTest {
	private static final HorrorConfig CONFIG = HorrorConfig.defaults();

	private static double weight(long surface, long underground, long otherDim, boolean slept) {
		return NightTally.weight(surface, underground, otherDim, slept, CONFIG);
	}

	@Test
	void nightOnTheSurfaceCountsInFull() {
		assertEquals(1.0, weight(12000, 0, 0, false));
	}

	@Test
	void nightUndergroundCountsForLess() {
		assertEquals(0.25, weight(0, 12000, 0, false));
	}

	@Test
	void nightInAnotherDimensionCountsForLess() {
		assertEquals(0.25, weight(0, 0, 12000, false));
	}

	@Test
	void mixedNightIsAveragedByTicks() {
		assertEquals(0.625, weight(6000, 6000, 0, false));
	}

	@Test
	void sleepingCountsInFullWhereverTheNightWasSpent() {
		assertEquals(1.0, weight(0, 12000, 0, true));
		assertEquals(1.0, weight(0, 0, 12000, true));
		assertEquals(1.0, weight(0, 0, 0, true));
	}

	@Test
	void nightSpentOfflineCountsForNothing() {
		assertEquals(0.0, weight(0, 0, 0, false));
	}
}
