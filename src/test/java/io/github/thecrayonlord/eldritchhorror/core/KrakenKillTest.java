package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.thecrayonlord.eldritchhorror.core.KrakenKill.Blow;
import org.junit.jupiter.api.Test;

class KrakenKillTest {
	private static final HorrorConfig C = HorrorConfig.defaults();

	@Test
	void aBlowCountsInFullOnlyWhileItIsExposed() {
		assertEquals(290, KrakenKill.healthAfter(300, 10, true, C));
		assertEquals(298.5, KrakenKill.healthAfter(300, 10, false, C));
	}

	@Test
	void itsHealthGoesNoLowerThanNothing() {
		assertEquals(0, KrakenKill.healthAfter(3, 10, true, C));
		assertEquals(0, KrakenKill.healthAfter(1.5, 10, false, C));
	}

	@Test
	void ofBlowsWithinHalfASecondOnlyTheGreatestCounts() {
		assertEquals(6, Blow.counted(Blow.NONE, 6, 0));
		Blow first = Blow.after(Blow.NONE, 6, 0);
		assertEquals(0, Blow.counted(first, 5, 1));
		assertEquals(2, Blow.counted(first, 8, 9));
		// The greater one does not begin the time anew.
		Blow greater = Blow.after(first, 8, 9);
		assertEquals(new Blow(8, 0), greater);
		assertEquals(greater, Blow.after(greater, 1, 9));
		assertEquals(5, Blow.counted(greater, 5, 10));
		assertEquals(new Blow(5, 10), Blow.after(greater, 5, 10));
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
