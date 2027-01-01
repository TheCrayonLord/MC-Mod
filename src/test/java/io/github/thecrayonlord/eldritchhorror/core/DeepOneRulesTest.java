package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DeepOneRulesTest {
	private static final HorrorConfig C = HorrorConfig.defaults();
	/* As near to 1 as a random number from 0 up to 1 can be. */
	private static final double HIGHEST = Math.nextDown(1.0);

	@Test
	void mayRaidSomeoneOnTheShoreAtNight() {
		assertTrue(DeepOneRules.mayRaid(2, true, true, true, false, false, false, false, false, C));
		assertTrue(DeepOneRules.mayRaid(7, true, true, true, false, false, false, false, false, C));
	}

	@ParameterizedTest
	@CsvSource({
			"false, true, true, false, false, false, false, false",
			"true, false, true, false, false, false, false, false",
			"true, true, false, false, false, false, false, false",
			"true, true, true, true, false, false, false, false",
			"true, true, true, false, true, false, false, false",
			"true, true, true, false, false, true, false, false",
			"true, true, true, false, false, false, true, false",
			"true, true, true, false, false, false, false, true"})
	void anyOneThingKeepsThemSafe(boolean night, boolean overworld, boolean nearShore, boolean creativeOrSpectator,
			boolean asleep, boolean carried, boolean screecherVisitNear, boolean peaceful) {
		assertFalse(DeepOneRules.mayRaid(2, night, overworld, nearShore, creativeOrSpectator, asleep, carried,
				screecherVisitNear, peaceful, C));
	}

	@Test
	void notBeforeTheirStage() {
		assertFalse(DeepOneRules.mayRaid(1, true, true, true, false, false, false, false, false, C));
	}

	@ParameterizedTest
	@CsvSource({
			// Stage, grudge, the least and the most that come.
			"2, 0, 3, 4", "3, 0, 3, 4", "4, 0, 6, 8", "7, 0, 6, 8",
			"2, 2, 5, 6", "4, 2, 8, 10",
			// No grudge counts for more than the limit on it.
			"2, 9, 7, 8", "4, 9, 10, 12"})
	void groupSizeGrowsWithStageAndGrudge(int stage, int grudge, int least, int most) {
		assertEquals(least, DeepOneRules.groupSize(stage, grudge, 0, C));
		assertEquals(most, DeepOneRules.groupSize(stage, grudge, HIGHEST, C));
	}

	@Test
	void everySizeBetweenTheLimitsCanCome() {
		assertEquals(6, DeepOneRules.groupSize(4, 0, 0.3, C));
		assertEquals(7, DeepOneRules.groupSize(4, 0, 0.5, C));
		assertEquals(8, DeepOneRules.groupSize(4, 0, 0.7, C));
	}

	@Test
	void groupSizeIsNeverAboveTheCapNearAPlayer() {
		HorrorConfig few = TestConfigs.with("deepOneMaxNearPlayer", 5);
		assertEquals(5, DeepOneRules.groupSize(4, 0, 0, few));
		assertEquals(5, DeepOneRules.groupSize(2, 4, HIGHEST, few));
	}

	@Test
	void noLargerRaidsWhenTheRaidStageIsPastTheLast() {
		HorrorConfig never = TestConfigs.with("deepOneRaidFromStage", 8);
		assertEquals(4, DeepOneRules.groupSize(never.lastStage(), 0, HIGHEST, never));
	}

	@Test
	void theWaitShortensWithGrudgeButNeverBelowAFifth() {
		assertEquals(6000, DeepOneRules.wait(6000, 0, C));
		assertEquals(4200, DeepOneRules.wait(6000, 2, C));
		assertEquals(1200, DeepOneRules.wait(6000, 16, C));
		assertEquals(1200, DeepOneRules.wait(6000, Integer.MAX_VALUE, C));
		// A fifth that is not a whole number of ticks is rounded up.
		assertEquals(3, DeepOneRules.wait(11, 16, C));
	}

	@Test
	void eachKillAddsToTheGrudgeUpToTheLimit() {
		assertEquals(1, DeepOneRules.grudgeAfterKill(0, C));
		assertEquals(4, DeepOneRules.grudgeAfterKill(3, C));
		assertEquals(4, DeepOneRules.grudgeAfterKill(4, C));
		assertEquals(4, DeepOneRules.grudgeAfterKill(2, TestConfigs.with("deepOneGrudgePerKill", 8)));
	}

	@Test
	void aQuietNightLowersTheGrudgeByOne() {
		assertEquals(2, DeepOneRules.grudgeAfterNight(3, false));
		assertEquals(0, DeepOneRules.grudgeAfterNight(1, false));
		assertEquals(0, DeepOneRules.grudgeAfterNight(0, false));
		assertEquals(3, DeepOneRules.grudgeAfterNight(3, true));
	}

	@Test
	void staysWhileItHasSomeoneNearItsWaterAtNight() {
		assertFalse(DeepOneRules.turnsBack(0, false, true, C));
		assertFalse(DeepOneRules.turnsBack(24, false, true, C));
	}

	@Test
	void turnsBackAtDawnTooFarFromWaterOrWithNobodyToGoFor() {
		assertTrue(DeepOneRules.turnsBack(0, true, true, C));
		assertTrue(DeepOneRules.turnsBack(24.1, false, true, C));
		assertTrue(DeepOneRules.turnsBack(0, false, false, C));
	}
}
