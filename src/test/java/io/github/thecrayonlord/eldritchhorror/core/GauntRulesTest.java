package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GauntRulesTest {
	private static final HorrorConfig C = HorrorConfig.defaults();

	@Test
	void mayTakeSomeoneOutUnderTheNightSky() {
		assertTrue(GauntRules.mayTake(3, true, true, true, false, false, false, false, false, false, false, false, false, C));
		assertTrue(GauntRules.mayTake(7, true, true, true, false, false, false, false, false, false, false, false, false, C));
	}

	@ParameterizedTest
	@CsvSource({
			"false, true, true, false, false, false, false, false, false, false, false, false",
			"true, false, true, false, false, false, false, false, false, false, false, false",
			"true, true, false, false, false, false, false, false, false, false, false, false",
			"true, true, true, true, false, false, false, false, false, false, false, false",
			"true, true, true, false, true, false, false, false, false, false, false, false",
			"true, true, true, false, false, true, false, false, false, false, false, false",
			"true, true, true, false, false, false, true, false, false, false, false, false",
			"true, true, true, false, false, false, false, true, false, false, false, false",
			"true, true, true, false, false, false, false, false, true, false, false, false",
			"true, true, true, false, false, false, false, false, false, true, false, false",
			"true, true, true, false, false, false, false, false, false, false, true, false",
			"true, true, true, false, false, false, false, false, false, false, false, true"})
	void anyOneThingKeepsThemSafe(boolean night, boolean overworld, boolean openSky, boolean eyesUnderWater, boolean asleep,
			boolean gliding, boolean creativeOrSpectator, boolean alreadyCarried, boolean recentlyCarried, boolean nearLantern,
			boolean screecherVisitNear, boolean peaceful) {
		assertFalse(GauntRules.mayTake(3, night, overworld, openSky, eyesUnderWater, asleep, gliding,
				creativeOrSpectator, alreadyCarried, recentlyCarried, nearLantern, screecherVisitNear, peaceful, C));
	}

	@Test
	void notBeforeTheirStage() {
		assertFalse(GauntRules.mayTake(2, true, true, true, false, false, false, false, false, false, false, false, false, C));
	}

	@Test
	void theyComeInPairsFromTheirPairStage() {
		assertEquals(1, GauntRules.howMany(3, C));
		assertEquals(1, GauntRules.howMany(4, C));
		assertEquals(2, GauntRules.howMany(5, C));
		assertEquals(2, GauntRules.howMany(7, C));
	}

	@Test
	void neverInPairsWhenThePairStageIsPastTheLast() {
		HorrorConfig never = GauntConfigs.with("gauntPairFromStage", 8);
		assertEquals(1, GauntRules.howMany(never.lastStage(), never));
	}

	@Test
	void givesUpAtDawnOrWhenItsPatienceEnds() {
		assertFalse(GauntRules.givesUp(0, false, C));
		assertFalse(GauntRules.givesUp(599, false, C));
		assertTrue(GauntRules.givesUp(600, false, C));
		assertTrue(GauntRules.givesUp(0, true, C));
	}
}
