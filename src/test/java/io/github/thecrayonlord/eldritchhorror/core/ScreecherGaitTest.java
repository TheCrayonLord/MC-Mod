package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ScreecherGaitTest {
	@Test
	void bentLowItStaysLowWhateverItDoes() {
		for (boolean climbing : new boolean[] {false, true}) {
			for (double speed : new double[] {0, 9}) {
				assertEquals(ScreecherGait.STOOP, ScreecherGait.of(ScreecherPosture.STOOPED, climbing, true, speed));
				assertEquals(ScreecherGait.CRAWL, ScreecherGait.of(ScreecherPosture.CRAWLING, climbing, false, speed));
			}
		}
	}

	@Test
	void standingItGoesByWhatItIsDoing() {
		assertEquals(ScreecherGait.CLIMB, ScreecherGait.of(ScreecherPosture.STANDING, true, false, 0));
		assertEquals(ScreecherGait.IDLE, ScreecherGait.of(ScreecherPosture.STANDING, false, true, 0));
		assertEquals(ScreecherGait.FLEE, ScreecherGait.of(ScreecherPosture.STANDING, false, true, 2));
		assertEquals(ScreecherGait.WALK, ScreecherGait.of(ScreecherPosture.STANDING, false, false, 2));
	}

	/** At the speed of its run, the steps of its walk would be a blur. */
	@Test
	void breaksIntoARunWhenItGoesTooFastToWalk() {
		double walk = ScreecherGait.WALK.speed();
		assertEquals(ScreecherGait.WALK, ScreecherGait.of(ScreecherPosture.STANDING, false, false, 2 * walk));
		assertEquals(ScreecherGait.RUN, ScreecherGait.of(ScreecherPosture.STANDING, false, false, 2 * walk + 0.1));
	}

	@Test
	void stepsKeepPaceWithTheGround() {
		for (ScreecherGait gait : ScreecherGait.values()) {
			if (gait == ScreecherGait.IDLE) {
				assertEquals(1, gait.rate(0));
				assertEquals(1, gait.rate(5));
				continue;
			}
			assertEquals(0, gait.rate(0), "it holds still when it stops");
			assertEquals(0.5, gait.rate(gait.speed() / 2), 1e-9);
			assertEquals(2, gait.rate(gait.speed() * 2), 1e-9);
			assertTrue(gait.rate(1000) < 10, "its limbs should not blur");
		}
	}

	/** In a tunnel or a doorway it must not put its head through the ceiling. */
	@Test
	void looksUpLessWhereThereIsLittleRoom() {
		assertEquals(-45, ScreecherGait.IDLE.pitch(-90));
		assertEquals(45, ScreecherGait.IDLE.pitch(90));
		assertEquals(-10, ScreecherGait.RUN.pitch(-10));
		assertTrue(ScreecherGait.CRAWL.pitch(-90) > ScreecherGait.STOOP.pitch(-90));
		assertTrue(ScreecherGait.STOOP.pitch(-90) > -45);
	}

	@Test
	void turnsItsHeadLessBetweenWalls() {
		assertEquals(75, ScreecherGait.IDLE.yaw(170));
		assertEquals(-75, ScreecherGait.CLIMB.yaw(-170));
		assertEquals(30, ScreecherGait.CRAWL.yaw(30));
		assertTrue(ScreecherGait.CRAWL.yaw(90) < 75 && ScreecherGait.STOOP.yaw(90) < 75);
	}
}
