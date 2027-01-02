package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StrangerPlaceTest {
	@ParameterizedTest
	@CsvSource({
			"false, false, false, false, ELSEWHERE",
			"true, false, false, false, WATER",
			"false, true, false, false, WATER",
			"false, false, true, false, WATER",
			"false, false, false, true, FOREST"})
	void eachSignAloneDecides(boolean nearWater, boolean wetLand, boolean rain, boolean forest, StrangerPlace place) {
		assertEquals(place, StrangerPlace.of(nearWater, wetLand, rain, forest));
	}

	@ParameterizedTest
	@CsvSource({"true, false, false", "false, true, false", "false, false, true", "true, true, true"})
	void waterWinsOverForest(boolean nearWater, boolean wetLand, boolean rain) {
		assertEquals(StrangerPlace.WATER, StrangerPlace.of(nearWater, wetLand, rain, true));
	}
}
