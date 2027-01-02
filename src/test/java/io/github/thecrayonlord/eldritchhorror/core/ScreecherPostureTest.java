package io.github.thecrayonlord.eldritchhorror.core;

import static io.github.thecrayonlord.eldritchhorror.core.ScreecherPosture.CRAWLING;
import static io.github.thecrayonlord.eldritchhorror.core.ScreecherPosture.STANDING;
import static io.github.thecrayonlord.eldritchhorror.core.ScreecherPosture.STOOPED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ScreecherPostureTest {
	@ParameterizedTest
	@CsvSource({
			"5, STANDING, STANDING, STANDING",
			"4.9, STANDING, STANDING, STANDING",
			"4.8, STOOPED, STOOPED,",
			"2, STOOPED, STOOPED,",
			"1.9, STOOPED, STOOPED,",
			"1.8, CRAWLING,,",
			"1, CRAWLING,,",
			"0.9, CRAWLING,,",
			"0.8,,,"})
	void tallestThatFits(double room, ScreecherPosture gapOfOne, ScreecherPosture gapOfTwo, ScreecherPosture gapOfFive) {
		assertEquals(Optional.ofNullable(gapOfOne), ScreecherPosture.tallest(room, 1));
		assertEquals(Optional.ofNullable(gapOfTwo), ScreecherPosture.tallest(room, 2));
		assertEquals(Optional.ofNullable(gapOfFive), ScreecherPosture.tallest(room, 5));
	}

	/** A limit between the heights of two postures holds as well. */
	@Test
	void entersNoGapLowerThanTheLowest() {
		assertEquals(Optional.of(STOOPED), ScreecherPosture.tallest(3, 3));
		assertEquals(Optional.empty(), ScreecherPosture.tallest(2, 3));
		assertEquals(Optional.of(STOOPED), ScreecherPosture.tallest(4, 4));
		assertEquals(Optional.empty(), ScreecherPosture.tallest(3, 4));
	}

	@Test
	void eachFitsTheGapItIsFor() {
		for (ScreecherPosture posture : ScreecherPosture.values()) {
			assertTrue(posture.eyeHeight() < posture.height(), posture.name());
			assertTrue(posture.height() < Math.ceil(posture.height()), posture.name());
			assertEquals(posture, ScreecherPosture.byId(posture.ordinal()));
			assertEquals(posture != STANDING, posture.isLow());
		}
		assertTrue(STANDING.width() < 2);
		assertEquals(STOOPED.width(), CRAWLING.width());
		// What an open door leaves of a doorway.
		assertTrue(CRAWLING.width() < 13 / 16.0);
	}

	@Test
	void anUnknownIdStands() {
		assertEquals(STANDING, ScreecherPosture.byId(-1));
		assertEquals(STANDING, ScreecherPosture.byId(3));
	}
}
