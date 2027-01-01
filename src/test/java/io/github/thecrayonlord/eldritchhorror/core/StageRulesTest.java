package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StageRulesTest {
	private static final HorrorConfig CONFIG = HorrorConfig.defaults();

	private static int stageFor(double count) {
		return StageRules.stageFor(count, CONFIG);
	}

	private static StageRules.Advance atDusk(int stage, boolean omenPending, double count, boolean onSurface) {
		return StageRules.atDusk(stage, omenPending, count, onSurface, CONFIG);
	}

	@Test
	void stageStartsAtItsThreshold() {
		assertEquals(1, stageFor(0));
		assertEquals(1, stageFor(4.99));
		assertEquals(2, stageFor(5));
		assertEquals(3, stageFor(10));
		assertEquals(4, stageFor(20));
		assertEquals(5, stageFor(35));
		assertEquals(6, stageFor(50));
		assertEquals(7, stageFor(75));
		assertEquals(7, stageFor(1000));
	}

	@Test
	void reachingAThresholdBringsAnOmenFirst() {
		assertEquals(new StageRules.Advance(1, true), atDusk(1, false, 5, true));
	}

	@Test
	void stageAdvancesAtTheDuskAfterTheOmen() {
		assertEquals(new StageRules.Advance(2, false), atDusk(1, true, 5, true));
	}

	@Test
	void noOmenAwayFromTheSurface() {
		assertEquals(new StageRules.Advance(1, false), atDusk(1, false, 5, false));
	}

	@Test
	void pendingAdvanceWaitsForTheSurface() {
		assertEquals(new StageRules.Advance(1, true), atDusk(1, true, 5, false));
	}

	@Test
	void stagesAreNeverSkipped() {
		assertEquals(new StageRules.Advance(1, true), atDusk(1, false, 25, true));
		assertEquals(new StageRules.Advance(2, false), atDusk(1, true, 25, true));
	}

	@Test
	void lastStageStays() {
		assertEquals(new StageRules.Advance(7, false), atDusk(7, false, 1000, true));
	}
}
