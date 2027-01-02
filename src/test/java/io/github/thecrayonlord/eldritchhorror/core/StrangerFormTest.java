package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StrangerFormTest {
	private final HorrorConfig config = HorrorConfig.defaults();

	@ParameterizedTest
	@CsvSource({
			"false, false, false, HAT_AND_COAT",
			"false, false, true, ALMOST_VILLAGER",
			"false, true, false, ALMOST_VILLAGER",
			"false, true, true, ALMOST_VILLAGER"})
	void byDayASoundMindSeesNoTallFormAnywhere(boolean night, boolean dusk, boolean village, StrangerForm form) {
		for (StrangerPlace place : StrangerPlace.values()) {
			assertEquals(form, StrangerForm.choose(night, dusk, village, 0, place, config), place.name());
			assertEquals(form, StrangerForm.choose(night, dusk, village, 1, place, config), place.name());
		}
	}

	@ParameterizedTest
	@CsvSource({"WATER, MOURNER", "FOREST, BRANCH_CROWN", "ELSEWHERE, STITCHED_HIDE"})
	void atNightOrAtLowSanityThePlaceChoosesTheSkin(StrangerPlace place, StrangerForm form) {
		for (boolean dusk : new boolean[] {false, true}) {
			for (boolean village : new boolean[] {false, true}) {
				for (int tier = 0; tier <= 3; tier++) {
					assertEquals(form, StrangerForm.choose(true, dusk, village, tier, place, config), "at night");
				}
				assertEquals(form, StrangerForm.choose(false, dusk, village, 2, place, config), "at low sanity");
				assertEquals(form, StrangerForm.choose(false, dusk, village, 3, place, config), "at the lowest sanity");
			}
		}
	}

	@Test
	void theThreeSkinsStandAHeadAboveTheOthers() {
		assertEquals(1.9, StrangerForm.HAT_AND_COAT.height());
		assertEquals(1.9, StrangerForm.ALMOST_VILLAGER.height());
		assertEquals(2.9, StrangerForm.MOURNER.height());
		assertEquals(2.9, StrangerForm.BRANCH_CROWN.height());
		assertEquals(2.9, StrangerForm.STITCHED_HIDE.height());
	}

	@Test
	void eachFormIsAsWideAsItsModel() {
		assertEquals(0.45, StrangerForm.HAT_AND_COAT.halfWidth());
		assertEquals(0.45, StrangerForm.ALMOST_VILLAGER.halfWidth());
		assertEquals(0.4, StrangerForm.MOURNER.halfWidth());
		assertEquals(0.4, StrangerForm.BRANCH_CROWN.halfWidth());
		assertEquals(0.4, StrangerForm.STITCHED_HIDE.halfWidth());
	}

	@Test
	void theLowSanityTierIsASetting() {
		JsonObject json = new Gson().toJsonTree(config).getAsJsonObject();
		json.addProperty("strangerLowSanityTier", 1);
		HorrorConfig touchy = new Gson().fromJson(json, HorrorConfig.class);
		assertEquals(StrangerForm.BRANCH_CROWN,
				StrangerForm.choose(false, false, false, 1, StrangerPlace.FOREST, touchy));
	}
}
