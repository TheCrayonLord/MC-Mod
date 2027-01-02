package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class SanityModelTest {
	private static final HorrorConfig C = HorrorConfig.defaults();
	private static final SanityInputs NIGHT_OUTDOORS = new SanityInputs(true, true, false, 4, false, false);
	private static final SanityInputs DAY_OUTDOORS = new SanityInputs(false, true, false, 15, false, false);

	private static void assertAfterOneMinute(double expected, double before, SanityInputs in) {
		assertEquals(expected, SanityModel.step(before, in, 1, C), 1e-9);
	}

	private static SanityInputs underground(boolean night, int light) {
		return new SanityInputs(night, false, true, light, false, false);
	}

	private static SanityInputs indoors(boolean night, int light) {
		return new SanityInputs(night, false, false, light, false, false);
	}

	@Test
	void nightOutdoorsDrains() {
		assertAfterOneMinute(98.5, 100, NIGHT_OUTDOORS);
	}

	@Test
	void dayOutdoorsRestores() {
		assertAfterOneMinute(50.6, 50, DAY_OUTDOORS);
	}

	@Test
	void darkUndergroundDrainsByDayAndNight() {
		assertAfterOneMinute(49, 50, underground(false, 7));
		assertAfterOneMinute(49, 50, underground(true, 7));
		assertAfterOneMinute(50, 50, underground(false, 8));
	}

	@Test
	void firelightRestoresOnlyAtNight() {
		assertAfterOneMinute(49, 50, new SanityInputs(true, true, false, 12, false, false));
		assertAfterOneMinute(50.5, 50, indoors(true, 12));
		assertAfterOneMinute(50, 50, indoors(true, 11));
		assertAfterOneMinute(50, 50, indoors(false, 12));
	}

	@Test
	void darknessAboveGroundDoesNotDrain() {
		assertAfterOneMinute(50, 50, indoors(true, 0));
	}

	private static SanityInputs elsewhere(boolean night, int light) {
		return new SanityInputs(night, false, false, light, false, true);
	}

	@Test
	void nightInAnotherDimensionDrainsAtItsRate() {
		assertAfterOneMinute(50 - 1.5 / 4, 50, elsewhere(true, 0));
		assertAfterOneMinute(50, 50, elsewhere(false, 0));
		HorrorConfig none = TestConfigs.with("otherDimensionNightRate", 0);
		assertEquals(50, SanityModel.step(50, elsewhere(true, 0), 1, none));
	}

	@Test
	void otherChangesAreTheSameInAnotherDimension() {
		assertAfterOneMinute(50.5 - 1.5 / 4, 50, elsewhere(true, 12));
		assertAfterOneMinute(44 - 1.5 / 4, 50, new SanityInputs(true, false, false, 4, true, true));
	}

	@Test
	void theNightIsAsStrongAsItsPlace() {
		assertEquals(1, SanityModel.nightRate(true, false, C));
		assertEquals(0.25, SanityModel.nightRate(true, true, C));
		assertEquals(0, SanityModel.nightRate(false, false, C));
		assertEquals(0, SanityModel.nightRate(false, true, C));
	}

	@Test
	void seeingAHorrorStacksWithTheNight() {
		assertAfterOneMinute(42.5, 50, new SanityInputs(true, true, false, 4, true, false));
		assertAfterOneMinute(44, 50, new SanityInputs(false, false, false, 8, true, false));
	}

	@Test
	void changeIsInProportionToTime() {
		assertEquals(99.975, SanityModel.step(100, NIGHT_OUTDOORS, 1 / 60.0, C), 1e-9);
	}

	@Test
	void staysWithinTheScale() {
		assertEquals(0, SanityModel.step(0.1, NIGHT_OUTDOORS, 1, C));
		assertEquals(100, SanityModel.step(99.9, DAY_OUTDOORS, 1, C));
	}

	/**
	 * The tier at the end of each night, from the first, for a player who starts sane and is always
	 * outdoors. One who sleeps goes to bed a minute after dusk.
	 */
	private static List<Integer> tiersAfterNights(int nights, boolean sleeps) {
		// The dark part of Minecraft's 20 minute day, and the rest of it.
		double night = (23460 - 12542) / 1200.0;
		double day = 20 - night;
		double sanity = C.sanity().sanityMax();
		List<Integer> tiers = new ArrayList<>();
		for (int i = 0; i < nights; i++) {
			sanity = SanityModel.step(sanity, DAY_OUTDOORS, day, C);
			sanity = SanityModel.step(sanity, NIGHT_OUTDOORS, sleeps ? 1 : night, C);
			if (sleeps) {
				sanity = Math.min(C.sanity().sanityMax(), sanity + C.sanity().restoreSleep());
			}
			tiers.add(SanityModel.tier(sanity, C));
		}
		return tiers;
	}

	@Test
	void nightsOutOfBedWearSanityDown() {
		List<Integer> tiers = tiersAfterNights(20, false);
		int first = tiers.indexOf(1) + 1;
		int third = tiers.indexOf(3) + 1;
		assertTrue(first >= 4 && first <= 5, "the first tier came after nights: " + first);
		assertTrue(third >= 11 && third <= 12, "the third tier came after nights: " + third);
	}

	@Test
	void sleepEveryNightKeepsSanity() {
		assertEquals(Collections.nCopies(20, 0), tiersAfterNights(20, true));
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
