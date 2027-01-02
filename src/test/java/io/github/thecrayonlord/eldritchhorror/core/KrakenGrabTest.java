package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.Phase;
import io.github.thecrayonlord.eldritchhorror.core.KrakenGrab.End;
import io.github.thecrayonlord.eldritchhorror.core.KrakenGrab.State;
import io.github.thecrayonlord.eldritchhorror.core.KrakenGrab.Waters;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class KrakenGrabTest {
	private static final HorrorConfig C = HorrorConfig.defaults();

	/** A swimmer who does nothing, in deep water or out of it. */
	private static State ticks(State s, int ticks, boolean inDeepWater) {
		return ticks(s, ticks, inDeepWater ? Waters.OPEN : Waters.SHALLOW);
	}

	private static State ticks(State s, int ticks, Waters waters) {
		for (int i = 0; i < ticks; i++) {
			s = KrakenGrab.next(s, true, waters, false, false, C);
		}
		return s;
	}

	/** On which of these ticks, counted from 1, one who is held gets bitten. */
	private static List<Integer> bites(HorrorConfig c, int ticks, IntPredicate atTheBeak) {
		List<Integer> bites = new ArrayList<>();
		State s = KrakenGrab.at(Phase.GRIPPING);
		for (int i = 1; i <= ticks; i++) {
			s = KrakenGrab.next(s, true, Waters.OPEN, false, atTheBeak.test(i), c);
			if (s.bitten()) {
				bites.add(i);
			}
		}
		return bites;
	}

	@Test
	void warnsThenRisesThenPullsAndNeverLetsGo() {
		State s = ticks(KrakenGrab.at(Phase.STIRRING), 8 * 20 - 1, true);
		assertEquals(Phase.STIRRING, s.phase());
		s = ticks(s, 1, true);
		assertEquals(KrakenGrab.at(Phase.RISING), s);
		s = ticks(s, 2 * 20 - 1, true);
		assertEquals(Phase.RISING, s.phase());
		s = ticks(s, 1, true);
		assertEquals(KrakenGrab.at(Phase.GRIPPING), s);
		assertEquals(Phase.GRIPPING, ticks(s, 10 * 60 * 20, true).phase());
	}

	@Test
	void leavingDeepWaterEndsTheWarning() {
		State s = ticks(KrakenGrab.at(Phase.STIRRING), 20, false);
		assertEquals(Phase.STIRRING, s.phase());
		assertEquals(KrakenGrab.ended(End.SHALLOWS), ticks(s, 1, false));
	}

	@Test
	void aRoofEndsItOnlyOnceTheWarningIsOverAndWithNothingWon() {
		State s = ticks(KrakenGrab.at(Phase.STIRRING), 8 * 20 + 19, Waters.COVERED);
		assertEquals(Phase.STIRRING, s.phase());
		assertEquals(Phase.RISING, ticks(s, 1, Waters.OPEN).phase(), "it waits for them for a moment");
		assertEquals(KrakenGrab.ended(End.LET_GO), ticks(s, 1, Waters.COVERED));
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
		assertEquals(KrakenGrab.ended(End.CUT), KrakenGrab.next(KrakenGrab.at(phase), true, Waters.OPEN, true, true, C));
	}

	@ParameterizedTest
	@EnumSource(value = Phase.class, names = {"STIRRING", "RISING", "GRIPPING"})
	void endsWithTheSwimmerGone(Phase phase) {
		assertEquals(KrakenGrab.ended(End.SWIMMER_GONE), KrakenGrab.next(KrakenGrab.at(phase), false, Waters.OPEN, false, false, C));
	}

	@Test
	void bitesOnceAnIntervalAtTheBeakAndNotOnArriving() {
		assertEquals(List.of(), bites(C, 200, tick -> false));
		assertEquals(List.of(30, 50, 70), bites(C, 80, tick -> tick > 10));
		assertEquals(List.of(5, 10, 15, 20), bites(TestConfigs.with("krakenBiteSeconds", 0.25), 20, tick -> true));
	}

	@Test
	void oneWhoIsPushedAsideForAMomentGainsNoMore() {
		assertEquals(List.of(25, 45), bites(C, 50, tick -> tick <= 10 || tick > 15));
	}

	@Test
	void bitesNobodyBeforeItHasHold() {
		for (Phase phase : new Phase[] {Phase.STIRRING, Phase.RISING}) {
			State s = KrakenGrab.at(phase);
			for (int i = 0; i < 39; i++) {
				s = KrakenGrab.next(s, true, Waters.OPEN, false, true, C);
				assertFalse(s.bitten());
			}
		}
	}

	@Test
	void theEndIsTheEnd() {
		State over = KrakenGrab.ended(End.CUT);
		assertEquals(over, KrakenGrab.next(over, false, Waters.SHALLOW, false, true, C));
	}
}
