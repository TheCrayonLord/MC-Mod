package io.github.thecrayonlord.eldritchhorror.core;

import static io.github.thecrayonlord.eldritchhorror.core.GauntFlight.Phase.CLIMB;
import static io.github.thecrayonlord.eldritchhorror.core.GauntFlight.Phase.CRUISE;
import static io.github.thecrayonlord.eldritchhorror.core.GauntFlight.Phase.DESCEND;
import static io.github.thecrayonlord.eldritchhorror.core.GauntFlight.Phase.DROP;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class GauntFlightTest {
	private static final HorrorConfig C = HorrorConfig.defaults();
	private static final GauntFlight.Plan PLAN = new GauntFlight.Plan(1, 0, 150);
	/* The default drop search time, in ticks. */
	private static final int SEARCH_TICKS = 100;

	private static GauntFlight.Phase next(GauntFlight.Phase now, double height, double travelled, boolean safeBelow,
			int ticksSearching) {
		return GauntFlight.next(now, height, travelled, PLAN, safeBelow, ticksSearching, 0, C);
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
		assertEquals(DROP, GauntFlight.next(now, 12, 0, PLAN, false, 0, 10, C));
	}

	@Test
	void lessDamageDoesNot() {
		assertEquals(CLIMB, GauntFlight.next(CLIMB, 12, 0, PLAN, false, 0, 9.9, C));
	}

	@Test
	void climbsToTheCarryHeight() {
		assertEquals(CLIMB, next(CLIMB, 17.9, 0, true, 0));
		assertEquals(CRUISE, next(CLIMB, 18, 0, true, 0));
	}

	@Test
	void cruisesUntilItHasGoneFarEnough() {
		assertEquals(CRUISE, next(CRUISE, 18, 149.9, true, 0));
		assertEquals(DESCEND, next(CRUISE, 18, 150, true, 0));
	}

	@Test
	void looksForSafeGroundBeforeItDescends() {
		assertEquals(CRUISE, next(CRUISE, 18, 160, false, SEARCH_TICKS - 1));
	}

	@Test
	void descendsAnywayWhenTheSearchTimeRunsOut() {
		assertEquals(DESCEND, next(CRUISE, 18, 160, false, SEARCH_TICKS));
		assertEquals(DESCEND, next(DESCEND, 14, 170, false, SEARCH_TICKS));
		assertEquals(DROP, next(DESCEND, 9, 180, false, SEARCH_TICKS));
	}

	@Test
	void dropsAtTheDropHeight() {
		assertEquals(DESCEND, next(DESCEND, 9.1, 160, true, 0));
		assertEquals(DROP, next(DESCEND, 9, 160, true, 0));
		assertEquals(DROP, next(DESCEND, 4, 160, true, 0));
	}

	@Test
	void cruisesOnWhenTheGroundBelowStopsBeingSafe() {
		assertEquals(CRUISE, next(DESCEND, 14, 160, false, 0));
		assertEquals(CRUISE, next(DESCEND, 9, 160, false, 0));
	}

	@Test
	void aDropStaysADrop() {
		assertEquals(DROP, next(DROP, 5, 160, false, 0));
	}

	/** The game takes one point of health for each block fallen beyond the third. */
	@Test
	void theFallFromTheDefaultDropHeightCanBeSurvived() {
		int damage = C.gauntDropHeight() - 3;
		assertEquals(6, damage);
		assertTrue(damage < 20);
	}
}
