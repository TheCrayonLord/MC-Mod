package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SanityModelTest {
	private static final HorrorConfig C = HorrorConfig.defaults();
	private static final SanityInputs NIGHT_OUTDOORS = new SanityInputs(true, true, false, 4, false);
	private static final SanityInputs DAY_OUTDOORS = new SanityInputs(false, true, false, 15, false);

	private static void assertAfterOneMinute(double expected, double before, SanityInputs in) {
		assertEquals(expected, SanityModel.step(before, in, 1, C), 1e-9);
	}

	private static SanityInputs underground(boolean night, int light) {
		return new SanityInputs(night, false, true, light, false);
	}

	private static SanityInputs indoors(boolean night, int light) {
		return new SanityInputs(night, false, false, light, false);
	}

	@Test
	void nightOutdoorsDrains() {
		assertAfterOneMinute(99.4, 100, NIGHT_OUTDOORS);
	}

	@Test
	void dayOutdoorsRestores() {
		assertAfterOneMinute(51.0, 50, DAY_OUTDOORS);
	}

	@Test
	void darkUndergroundDrainsByDayAndNight() {
		assertAfterOneMinute(49.6, 50, underground(false, 4));
		assertAfterOneMinute(49.6, 50, underground(true, 4));
		assertAfterOneMinute(50, 50, underground(false, 5));
	}

	@Test
	void firelightRestoresOnlyAtNight() {
		assertAfterOneMinute(49.9, 50, new SanityInputs(true, true, false, 12, false));
		assertAfterOneMinute(50.5, 50, indoors(true, 12));
		assertAfterOneMinute(50, 50, indoors(true, 11));
		assertAfterOneMinute(50, 50, indoors(false, 12));
	}

	@Test
	void darknessAboveGroundDoesNotDrain() {
		assertAfterOneMinute(50, 50, indoors(true, 0));
	}

	@Test
	void seeingAHorrorStacksWithTheNight() {
		assertAfterOneMinute(43.4, 50, new SanityInputs(true, true, false, 4, true));
		assertAfterOneMinute(44, 50, new SanityInputs(false, false, false, 8, true));
	}

	@Test
	void changeIsInProportionToTime() {
		assertEquals(99.99, SanityModel.step(100, NIGHT_OUTDOORS, 1 / 60.0, C), 1e-9);
	}

	@Test
	void staysWithinTheScale() {
		assertEquals(0, SanityModel.step(0.1, NIGHT_OUTDOORS, 1, C));
		assertEquals(100, SanityModel.step(99.9, DAY_OUTDOORS, 1, C));
	}

	@Test
	void tiersBeginBelowTheirLimits() {
		assertEquals(0, SanityModel.tier(100, C));
		assertEquals(0, SanityModel.tier(70, C));
		assertEquals(1, SanityModel.tier(69.9, C));
		assertEquals(1, SanityModel.tier(40, C));
		assertEquals(2, SanityModel.tier(39.9, C));
		assertEquals(2, SanityModel.tier(20, C));
		assertEquals(3, SanityModel.tier(19.9, C));
		assertEquals(3, SanityModel.tier(0, C));
	}
}
