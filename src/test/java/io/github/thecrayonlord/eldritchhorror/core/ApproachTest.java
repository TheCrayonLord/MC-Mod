package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ApproachTest {
	private static final float[] ZEROS = {0F, -0F};

	@Test
	void goesAStepAtATimeAndNoFarther() {
		assertEquals(3, Approach.value(1, 9, 2));
		assertEquals(-1, Approach.value(1, -9, 2));
		assertEquals(2, Approach.value(1, 2, 5));
		assertEquals(0, Approach.value(1, 0, 5));
		assertEquals(7, Approach.value(7, 7, 2));
	}

	@Test
	void turnsTheShorterWayRound() {
		assertEquals(175, Approach.degrees(170, -170, 5));
		assertEquals(190, Approach.degrees(170, -170, 90));
		assertEquals(-5, Approach.degrees(0, 350, 5));
		assertEquals(725, Approach.degrees(720, 90, 5));
		assertEquals(-180, Approach.degrees(0, 180, 360));
	}

	/** Something right ahead is at either zero, by the signs that it was worked out from. The game's own helper throws at one. */
	@Test
	void oneZeroIsAsGoodAsTheOther() {
		for (float current : ZEROS) {
			for (float target : ZEROS) {
				for (float step : new float[] {0, 15}) {
					assertEquals(0F, Approach.value(current, target, step));
					assertEquals(0F, Approach.degrees(current, target, step));
				}
			}
		}
	}

	/** It never ends up at the other zero, which would be passed on to the game. */
	@Test
	void comesToPlainZeroFromEitherSide() {
		for (float from : new float[] {-3, 3}) {
			for (float target : ZEROS) {
				assertEquals(0F, Approach.value(from, target, 5));
				assertEquals(0F, Approach.degrees(from, target, 5));
			}
		}
	}

	@Test
	void staysWhereItIsWithoutATarget() {
		assertEquals(4, Approach.value(4, Float.NaN, 2));
		assertEquals(4, Approach.degrees(4, Float.NaN, 2));
		assertEquals(4, Approach.degrees(4, Float.POSITIVE_INFINITY, 2));
	}

	@Test
	void getsOverHavingBeenNowhere() {
		assertEquals(4, Approach.value(Float.NaN, 4, 2));
		assertEquals(4, Approach.degrees(Float.NaN, 4, 2));
	}

	/** As the screecher's head is turned and bent every tick, whichever zeros it is at and wanted at. */
	@ParameterizedTest
	@EnumSource
	void aHeadThatLooksStraightAheadStaysSo(ScreecherGait gait) {
		for (float current : ZEROS) {
			for (float wanted : ZEROS) {
				assertEquals(0F, Approach.value(current, (float) gait.yaw(wanted), 15), "yaw");
				assertEquals(0F, Approach.value(current, (float) gait.pitch(wanted), 15), "pitch");
			}
		}
	}
}
