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
			"false, true, true, ALMOST_VILLAGER",
			"true, false, false, TALL_PALE",
			"true, false, true, TALL_PALE",
			"true, true, false, TALL_PALE",
			"true, true, true, TALL_PALE"})
	void timeAndPlaceChooseTheFormForASoundMind(boolean night, boolean dusk, boolean village, StrangerForm form) {
		assertEquals(form, StrangerForm.choose(night, dusk, village, 0, config));
	}

	@Test
	void lowSanityShowsTheTallPaleFormByDay() {
		assertEquals(StrangerForm.TALL_PALE, StrangerForm.choose(false, false, false, 2, config));
		assertEquals(StrangerForm.TALL_PALE, StrangerForm.choose(false, false, false, 3, config));
		assertEquals(StrangerForm.HAT_AND_COAT, StrangerForm.choose(false, false, false, 1, config));
	}

	@Test
	void theTallPaleFormStandsAHeadAboveTheOthers() {
		assertEquals(1.9, StrangerForm.HAT_AND_COAT.height());
		assertEquals(1.9, StrangerForm.ALMOST_VILLAGER.height());
		assertEquals(2.9, StrangerForm.TALL_PALE.height());
	}

	@Test
	void eachFormIsAsWideAsItsModel() {
		assertEquals(0.45, StrangerForm.HAT_AND_COAT.halfWidth());
		assertEquals(0.45, StrangerForm.ALMOST_VILLAGER.halfWidth());
		assertEquals(0.4, StrangerForm.TALL_PALE.halfWidth());
	}

	@Test
	void theLowSanityTierIsASetting() {
		JsonObject json = new Gson().toJsonTree(config).getAsJsonObject();
		json.addProperty("strangerLowSanityTier", 1);
		HorrorConfig touchy = new Gson().fromJson(json, HorrorConfig.class);
		assertEquals(StrangerForm.TALL_PALE, StrangerForm.choose(false, false, false, 1, touchy));
	}
}
