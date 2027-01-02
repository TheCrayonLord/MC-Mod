package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class KrakenWoundsTest {
	private static final HorrorConfig C = HorrorConfig.defaults();
	private static final int FULL = C.krakenFight().health();
	private static final long DAY = 24000;

	@Test
	void healsInAStraightLineOverTheDays() {
		assertEquals(FULL, KrakenWounds.left(FULL, 0, C));
		assertEquals(FULL * 2 / 3.0, KrakenWounds.left(FULL, DAY, C), 1e-9);
		assertEquals(FULL / 3.0, KrakenWounds.left(FULL, 2 * DAY, C), 1e-9);
		assertEquals(0, KrakenWounds.left(FULL, 3 * DAY, C), 1e-9);
		assertEquals(0, KrakenWounds.left(FULL, Long.MAX_VALUE, C));
		// As fast from any harm, so a lesser one is gone sooner.
		assertEquals(100 - FULL / 6.0, KrakenWounds.left(100, DAY / 2, C), 1e-9);
		assertEquals(0, KrakenWounds.left(100, DAY, C));
		// As after the time of the world was set back.
		assertEquals(100, KrakenWounds.left(100, -DAY, C));
	}

	@Test
	void zeroDaysKeepsNothing() {
		HorrorConfig never = TestConfigs.with("krakenWoundHealDays", 0);
		assertEquals(0, KrakenWounds.left(400, 0, never));
		assertEquals(0, KrakenWounds.left(400, 1, never));
		assertEquals(0, KrakenWounds.kept(400, never));
	}

	@Test
	void keepsOnlyTheShare() {
		assertEquals(100, KrakenWounds.kept(200, C));
		assertEquals(50, KrakenWounds.kept(200, TestConfigs.with("krakenWoundKeepShare", 0.25)));
		assertEquals(0, KrakenWounds.kept(200, TestConfigs.with("krakenWoundKeepShare", 0)));
		assertEquals(200, KrakenWounds.kept(200, TestConfigs.with("krakenWoundKeepShare", 1)));
	}

	/** Also if its full health was set lower in the meantime: it is not dead before it is struck. */
	@Test
	void comesWithWhatIsNotOwed() {
		assertEquals(FULL, KrakenWounds.healthWith(0, C));
		assertEquals(FULL - 100.5, KrakenWounds.healthWith(100.5, C));
		assertEquals(1, KrakenWounds.healthWith(FULL, C));
		assertEquals(1, KrakenWounds.healthWith(5000, C));
	}
}
