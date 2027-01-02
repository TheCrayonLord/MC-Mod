package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ScreecherColourTest {
	@Test
	void goesByTheLandAndColdWins() {
		assertEquals(ScreecherColour.BONE_GREY, ScreecherColour.of(false, false));
		assertEquals(ScreecherColour.ASH_BLACK, ScreecherColour.of(false, true));
		assertEquals(ScreecherColour.GRAVE_PALE, ScreecherColour.of(true, false));
		assertEquals(ScreecherColour.GRAVE_PALE, ScreecherColour.of(true, true));
	}

	@Test
	void isFoundByItsOrdinalAndBoneGreyOtherwise() {
		for (ScreecherColour colour : ScreecherColour.values()) {
			assertEquals(colour, ScreecherColour.byId(colour.ordinal()));
		}
		assertEquals(ScreecherColour.BONE_GREY, ScreecherColour.byId(-1));
		assertEquals(ScreecherColour.BONE_GREY, ScreecherColour.byId(3));
	}

	@Test
	void namesItsTexture() {
		assertEquals("screecher_ash_black", ScreecherColour.ASH_BLACK.textureName());
	}
}
