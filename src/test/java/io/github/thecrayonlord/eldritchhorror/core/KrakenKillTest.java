package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class KrakenKillTest {
	private static final HorrorConfig C = HorrorConfig.defaults();

	@Test
	void aBlowCountsInFullOnlyWhileItIsExposed() {
		assertEquals(290, KrakenKill.healthAfter(300, 10, true, C));
		assertEquals(297.5, KrakenKill.healthAfter(300, 10, false, C));
	}

	@Test
	void itsHealthGoesNoLowerThanNothing() {
		assertEquals(0, KrakenKill.healthAfter(3, 10, true, C));
		assertEquals(0, KrakenKill.healthAfter(2.5, 10, false, C));
	}

	@Test
	void countsTheQuietInDaysOfTheGame() {
		assertEquals(5 * 24000, KrakenKill.quietTicks(C));
		assertEquals(0, KrakenKill.quietDays(0));
		assertEquals(1, KrakenKill.quietDays(1));
		assertEquals(1, KrakenKill.quietDays(24000));
		assertEquals(2, KrakenKill.quietDays(24001));
	}
}
