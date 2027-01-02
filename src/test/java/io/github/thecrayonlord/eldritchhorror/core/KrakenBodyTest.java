package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class KrakenBodyTest {
	private static final HorrorConfig C = HorrorConfig.defaults();

	@Test
	void theBeakIsAtItsDepthWhereThereIsWaterEnough() {
		assertEquals(48, KrakenBody.beakHeight(62, 20, C));
		assertEquals(48, KrakenBody.beakHeight(62, 41, C));
	}

	@Test
	void theWholeBodyStaysABlockAboveTheSeaBed() {
		assertEquals(50, KrakenBody.beakHeight(62, 43, C));
		assertEquals(0, KrakenBody.beakHeight(62, 43, C) - KrakenBody.BELOW - 43 - 1);
	}

	@Test
	void theBeakNeverComesToTheSurface() {
		assertEquals(59, KrakenBody.beakHeight(62, 58, C));
		assertTrue(KrakenBody.hasRoom(62, 51));
		assertFalse(KrakenBody.hasRoom(62, 51.5));
	}

	@Test
	void itPassesWellBelowItsPreyButNotThroughTheBed() {
		assertEquals(53, KrakenBody.passingHeight(61, 62, 20, C));
		assertEquals(54, KrakenBody.passingHeight(61, 62, 50, C));
		assertEquals(24, KrakenBody.passingHeight(20, 62, 20, C), "over a diver on the bed");
	}

	@Test
	void passesOverNothingThatWouldBringItToTheSurface() {
		assertTrue(KrakenBody.canPassOver(62, 55));
		assertFalse(KrakenBody.canPassOver(62, 55.5));
		assertEquals(59, KrakenBody.passingHeight(61, 62, 55, C));
	}
}
