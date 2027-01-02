package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class KrakenRulesTest {
	private static final HorrorConfig C = HorrorConfig.defaults();

	@Test
	void comesForABoatOnDeepOcean() {
		assertTrue(KrakenRules.mayCome(true, true, true, 20, false, false, false, false, C));
		assertTrue(KrakenRules.mayCome(true, true, true, 64, false, false, false, false, C));
	}

	@ParameterizedTest
	@CsvSource({
			"false, true, true, false, false, false, false",
			"true, false, true, false, false, false, false",
			"true, true, false, false, false, false, false",
			"true, true, true, true, false, false, false",
			"true, true, true, false, true, false, false",
			"true, true, true, false, false, true, false",
			"true, true, true, false, false, false, true"})
	void anyOneThingKeepsItAway(boolean inBoat, boolean overworld, boolean oceanBiome, boolean inGrace,
			boolean encounterNear, boolean creativeOrSpectator, boolean peaceful) {
		assertFalse(KrakenRules.mayCome(inBoat, overworld, oceanBiome, 20, inGrace, encounterNear, creativeOrSpectator,
				peaceful, C));
	}

	@Test
	void comesForASwimmerOnDeepOcean() {
		assertTrue(KrakenRules.mayTakeSwimmer(true, false, true, true, 20, false, false, false, false, C));
		assertFalse(KrakenRules.mayTakeSwimmer(true, false, true, true, 19, false, false, false, false, C));
	}

	@ParameterizedTest
	@CsvSource({
			"false, false, true, true, false, false, false, false",
			"true, true, true, true, false, false, false, false",
			"true, false, false, true, false, false, false, false",
			"true, false, true, false, false, false, false, false",
			"true, false, true, true, true, false, false, false",
			"true, false, true, true, false, true, false, false",
			"true, false, true, true, false, false, true, false",
			"true, false, true, true, false, false, false, true"})
	void anyOneThingKeepsItFromASwimmer(boolean inOpenWater, boolean riding, boolean overworld, boolean oceanBiome,
			boolean inGrace, boolean encounterNear, boolean creativeOrSpectator, boolean peaceful) {
		assertFalse(KrakenRules.mayTakeSwimmer(inOpenWater, riding, overworld, oceanBiome, 20, inGrace, encounterNear,
				creativeOrSpectator, peaceful, C));
	}

	@Test
	void looksForDiversLessTheDeeperTheyAre() {
		assertEquals(1, KrakenRules.searchRate(-0.2, C), "with their head out of it");
		assertEquals(1, KrakenRules.searchRate(1, C));
		assertEquals(0.55, KrakenRules.searchRate(12.5, C), 1e-9, "half way down");
		assertEquals(0.1, KrakenRules.searchRate(24, C), 1e-9);
		assertEquals(0.1, KrakenRules.searchRate(60, C), "no less below that");
	}

	@Test
	void mayBeSetNeverToFindThoseFarDown() {
		HorrorConfig blind = TestConfigs.with("krakenDeepSwimRate", 0);
		assertEquals(1, KrakenRules.searchRate(0.4, blind));
		assertEquals(0.5, KrakenRules.searchRate(12.5, blind), 1e-9);
		assertEquals(0, KrakenRules.searchRate(24, blind));
		assertEquals(0, KrakenRules.searchRate(200, blind));
	}

	@Test
	void mayBeSetToFindAllAlike() {
		HorrorConfig keen = TestConfigs.with("krakenDeepSwimRate", 1);
		assertEquals(1, KrakenRules.searchRate(12.5, keen));
		assertEquals(1, KrakenRules.searchRate(100, keen));
	}

	@Test
	void needsTheWholeDepth() {
		assertFalse(KrakenRules.mayCome(true, true, true, 19, false, false, false, false, C));
		HorrorConfig shallow = TestConfigs.with("krakenMinDepth", 6);
		assertTrue(KrakenRules.mayCome(true, true, true, 6, false, false, false, false, shallow));
	}
}
