package io.github.thecrayonlord.eldritchhorror.core;

import static io.github.thecrayonlord.eldritchhorror.core.GauntFlight.Phase.CLIMB;
import static io.github.thecrayonlord.eldritchhorror.core.GauntFlight.Phase.CRUISE;
import static io.github.thecrayonlord.eldritchhorror.core.GauntFlight.Phase.DESCEND;
import static io.github.thecrayonlord.eldritchhorror.core.GauntFlight.Phase.DROP;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class GauntFlightTest {
	private static final HorrorConfig C = HorrorConfig.defaults();
	private static final GauntFlight.Plan PLAN = new GauntFlight.Plan(1, 0, 150);
	private static GauntFlight.Phase next(GauntFlight.Phase now, double height, double travelled, boolean safeBelow) {
		return GauntFlight.next(now, height, travelled, PLAN, safeBelow, 0, C);
	}

	@ParameterizedTest
	@CsvSource({"0, 0", "0, 1", "1, 0", "1, 1", "0.25, 0.5"})
	void plansAUnitDirectionAndADistanceWithinTheLimits(double angle, double distance) {
		GauntFlight.Plan plan = GauntFlight.plan(angle, distance, C);
		assertEquals(1, Math.hypot(plan.dirX(), plan.dirZ()), 1e-9);
		assertEquals(120 + 100 * distance, plan.distance(), 1e-9);
	}

	@Test
	void theFirstRandomTurnsTheDirection() {
		GauntFlight.Plan quarter = GauntFlight.plan(0.25, 0, C);
		assertEquals(0, quarter.dirX(), 1e-9);
		assertEquals(1, quarter.dirZ(), 1e-9);
	}

	@ParameterizedTest
	@EnumSource(GauntFlight.Phase.class)
	void enoughDamageMakesItLetGoAtAnyTime(GauntFlight.Phase now) {
		assertEquals(DROP, GauntFlight.next(now, 12, 0, PLAN, false, 10, C));
	}

	@Test
	void lessDamageDoesNot() {
		assertEquals(CLIMB, GauntFlight.next(CLIMB, 12, 0, PLAN, false, 9.9, C));
	}

	@Test
	void climbsToTheCarryHeight() {
		assertEquals(CLIMB, next(CLIMB, 17.9, 0, true));
		assertEquals(CRUISE, next(CLIMB, 18, 0, true));
	}

	@Test
	void cruisesUntilItHasGoneFarEnough() {
		assertEquals(CRUISE, next(CRUISE, 18, 149.9, true));
		assertEquals(DESCEND, next(CRUISE, 18, 150, true));
	}

	@Test
	void fliesOnForAsLongAsTheGroundBelowIsUnsafe() {
		assertEquals(CRUISE, next(CRUISE, 18, 150, false));
		assertEquals(CRUISE, next(CRUISE, 9, 100_000, false));
	}

	@Test
	void turnsBackOnceItHasFlownTooFarForItsPlan() {
		assertFalse(GauntFlight.turnsBack(3 * 150, PLAN, C));
		assertTrue(GauntFlight.turnsBack(3 * 150 + 0.1, PLAN, C));
		HorrorConfig sooner = TestConfigs.with("gauntCarryTurnBackFactor", 2);
		assertFalse(GauntFlight.turnsBack(300, PLAN, sooner));
		assertTrue(GauntFlight.turnsBack(300.1, PLAN, sooner));
	}

	@Test
	void dropsAtTheDropHeight() {
		assertEquals(DESCEND, next(DESCEND, 9.1, 160, true));
		assertEquals(DROP, next(DESCEND, 9, 160, true));
		assertEquals(DROP, next(DESCEND, 4, 160, true));
	}

	@Test
	void cruisesOnWhenTheGroundBelowStopsBeingSafe() {
		assertEquals(CRUISE, next(DESCEND, 14, 160, false));
		assertEquals(CRUISE, next(DESCEND, 9, 160, false));
	}

	@Test
	void aDropStaysADrop() {
		assertEquals(DROP, next(DROP, 5, 160, false));
	}

	/** The game takes one point of health for each block fallen beyond the third. */
	@Test
	void theFallFromTheDefaultDropHeightCanBeSurvived() {
		int damage = C.gaunt().dropHeight() - 3;
		assertEquals(6, damage);
		assertTrue(damage < 20);
	}
}
