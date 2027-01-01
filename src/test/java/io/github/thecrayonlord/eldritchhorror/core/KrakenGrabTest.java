package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.Phase;
import io.github.thecrayonlord.eldritchhorror.core.KrakenGrab.End;
import io.github.thecrayonlord.eldritchhorror.core.KrakenGrab.State;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class KrakenGrabTest {
	private static final HorrorConfig C = HorrorConfig.defaults();

	/** A swimmer who does nothing, in deep water or out of it. */
	private static State ticks(State s, int ticks, boolean inDeepWater) {
		for (int i = 0; i < ticks; i++) {
			s = KrakenGrab.next(s, true, inDeepWater, false, false, C);
		}
		return s;
	}

	@Test
	void warnsThenRisesThenPullsThenLetsGo() {
		State s = ticks(KrakenGrab.at(Phase.STIRRING), 8 * 20 - 1, true);
		assertEquals(Phase.STIRRING, s.phase());
		s = ticks(s, 1, true);
		assertEquals(KrakenGrab.at(Phase.RISING), s);
		s = ticks(s, 2 * 20 - 1, true);
		assertEquals(Phase.RISING, s.phase());
		s = ticks(s, 1, true);
		assertEquals(KrakenGrab.at(Phase.GRIPPING), s);
		s = ticks(s, 15 * 20 - 1, true);
		assertEquals(Phase.GRIPPING, s.phase());
		assertEquals(KrakenGrab.ended(End.LET_GO), ticks(s, 1, true));
	}

	@Test
	void leavingDeepWaterEndsTheWarning() {
		State s = ticks(KrakenGrab.at(Phase.STIRRING), 20, false);
		assertEquals(Phase.STIRRING, s.phase());
		assertEquals(KrakenGrab.ended(End.SHALLOWS), ticks(s, 1, false));
	}

	@Test
	void aLeapOutOfTheWaterDoesNot() {
		State s = ticks(ticks(ticks(KrakenGrab.at(Phase.STIRRING), 20, false), 1, true), 20, false);
		assertEquals(Phase.STIRRING, s.phase());
	}

	@Test
	void takesNobodyWhoIsOutOfDeepWaterJustThen() {
		State s = ticks(ticks(KrakenGrab.at(Phase.STIRRING), 8 * 20 - 1, true), 5, false);
		assertEquals(Phase.STIRRING, s.phase());
		assertEquals(Phase.RISING, ticks(s, 1, true).phase());
	}

	@ParameterizedTest
	@EnumSource(value = Phase.class, names = {"RISING", "GRIPPING"})
	void onceItHasHoldShallowWaterIsNoHelpButCuttingIs(Phase phase) {
		assertEquals(phase, ticks(KrakenGrab.at(phase), 30, false).phase());
		assertEquals(KrakenGrab.ended(End.CUT), KrakenGrab.next(KrakenGrab.at(phase), true, true, true, true, C));
	}

	@ParameterizedTest
	@EnumSource(value = Phase.class, names = {"STIRRING", "RISING", "GRIPPING"})
	void endsWithTheSwimmerGone(Phase phase) {
		assertEquals(KrakenGrab.ended(End.SWIMMER_GONE), KrakenGrab.next(KrakenGrab.at(phase), false, true, false, false, C));
	}

	@Test
	void letsGoOfOneWhoHasNoAirLeftOnceItHasHold() {
		for (Phase phase : new Phase[] {Phase.RISING, Phase.GRIPPING}) {
			assertEquals(KrakenGrab.ended(End.LET_GO), KrakenGrab.next(KrakenGrab.at(phase), true, true, false, true, C));
		}
		assertEquals(Phase.STIRRING, KrakenGrab.next(KrakenGrab.at(Phase.STIRRING), true, true, false, true, C).phase());
	}

	@Test
	void theEndIsTheEnd() {
		State over = KrakenGrab.ended(End.CUT);
		assertEquals(over, KrakenGrab.next(over, false, false, false, true, C));
	}

	@Test
	void pullsToTheDepthButNotIntoTheFloorNorUp() {
		assertEquals(50, KrakenGrab.bottom(61, 62, 20, C));
		assertEquals(56, KrakenGrab.bottom(61, 62, 55, C), "a block above the floor");
		assertEquals(40, KrakenGrab.bottom(40, 62, 20, C), "a diver who is lower already");
		assertEquals(55.5, KrakenGrab.bottom(55.5, 62, 55, C), "one who is at the floor already");
	}
}
