package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.End;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.Phase;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter.State;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class KrakenEncounterTest {
	private static final HorrorConfig C = HorrorConfig.defaults();
	private static final int DEEP = 20;
	private static final int SHALLOW = 19;
	private static final double HERE = 0;
	private static final double AWAY = 24;

	private static State in(Phase phase) {
		return new State(phase, 0, 0, End.NONE);
	}

	/** One tick with the boat ridden, in its place over deep water, and all four tentacles alive. */
	private static State tick(State s, int gripping) {
		return KrakenEncounter.next(s, true, true, DEEP, 4, gripping, HERE, C);
	}

	private static State ticks(State s, int count, int gripping) {
		for (int i = 0; i < count; i++) {
			s = tick(s, gripping);
		}
		return s;
	}

	private static State ended(End end, double crush) {
		return new State(Phase.ENDED, 0, crush, end);
	}

	@ParameterizedTest
	@EnumSource(names = {"STIRRING", "RISING", "GRIPPING"})
	void endsWhenTheBoatIsGone(Phase phase) {
		assertEquals(ended(End.BOAT_GONE, 0), KrakenEncounter.next(in(phase), false, false, DEEP, 4, 4, HERE, C));
	}

	@Test
	void stirsForAWhileAndThenRises() {
		State s = ticks(in(Phase.STIRRING), 8 * 20 - 1, 0);
		assertEquals(new State(Phase.STIRRING, 159, 0, End.NONE), s);
		assertEquals(in(Phase.RISING), tick(s, 0));
	}

	@Test
	void shallowWaterEndsTheStirring() {
		assertEquals(ended(End.SHALLOWS, 0),
				KrakenEncounter.next(in(Phase.STIRRING), true, true, SHALLOW, 0, 0, HERE, C));
	}

	@ParameterizedTest
	@EnumSource(names = {"RISING", "GRIPPING"})
	void shallowWaterIsNoEscapeOnceItRises(Phase phase) {
		assertEquals(phase, KrakenEncounter.next(in(phase), true, true, 0, 4, 1, HERE, C).phase());
	}

	@Test
	void risesForAWhileAndThenGrips() {
		State s = ticks(in(Phase.RISING), 2 * 20 - 1, 0);
		assertEquals(new State(Phase.RISING, 39, 0, End.NONE), s);
		assertEquals(in(Phase.GRIPPING), tick(s, 0));
	}

	@Test
	void oneTentacleCrushesInTheWholeTime() {
		State s = ticks(in(Phase.GRIPPING), 12 * 20 - 1, 1);
		assertEquals(Phase.GRIPPING, s.phase());
		assertEquals(239, s.ticksInPhase());
		assertEquals(11.95, s.crush(), 1e-6);
		s = tick(s, 1);
		assertEquals(Phase.ENDED, s.phase());
		assertEquals(End.CRUSHED, s.end());
	}

	@Test
	void threeTentaclesCrushInAThirdOfTheTime() {
		State s = ticks(in(Phase.GRIPPING), 4 * 20 - 1, 3);
		assertEquals(Phase.GRIPPING, s.phase());
		assertEquals(End.CRUSHED, tick(s, 3).end());
	}

	@Test
	void endsWhenEveryTentacleIsCut() {
		assertEquals(ended(End.ALL_CUT, 5),
				KrakenEncounter.next(new State(Phase.GRIPPING, 7, 5, End.NONE), true, true, DEEP, 0, 0, HERE, C));
	}

	@Test
	void aBoatThatNoneGripCanGetAway() {
		assertEquals(ended(End.ESCAPED, 0), KrakenEncounter.next(in(Phase.GRIPPING), true, true, DEEP, 4, 0, AWAY, C));
	}

	@Test
	void notFarEnoughIsNotAway() {
		assertEquals(Phase.GRIPPING,
				KrakenEncounter.next(in(Phase.GRIPPING), true, true, DEEP, 4, 0, AWAY - 0.01, C).phase());
	}

	@Test
	void aGrippedBoatIsNotAway() {
		assertEquals(Phase.GRIPPING, KrakenEncounter.next(in(Phase.GRIPPING), true, true, DEEP, 4, 1, AWAY, C).phase());
	}

	@Test
	void anEndIsFinal() {
		State s = ended(End.SHALLOWS, 3);
		assertSame(s, KrakenEncounter.next(s, false, false, 0, 0, 0, AWAY, C));
		assertSame(s, KrakenEncounter.next(s, true, true, DEEP, 4, 4, HERE, C));
	}

	/** Leaving the boat gives it up. */
	@ParameterizedTest
	@EnumSource(Phase.class)
	void aRiderMakesNoDifference(Phase phase) {
		State s = new State(phase, 39, 11.95, End.NONE);
		for (int depth : new int[] {SHALLOW, DEEP}) {
			for (int gripping : new int[] {0, 1}) {
				assertEquals(KrakenEncounter.next(s, true, true, depth, 4, gripping, AWAY, C),
						KrakenEncounter.next(s, true, false, depth, 4, gripping, AWAY, C));
			}
		}
	}

	@Test
	void slowsTheBoatBeforeTakingHoldOfIt() {
		assertEquals(0.4, KrakenEncounter.boatSpeedFactor(Phase.STIRRING, 0, C));
		assertEquals(0.4, KrakenEncounter.boatSpeedFactor(Phase.RISING, 0, C));
	}

	@Test
	void holdsTheBoatWhileAnyGrip() {
		assertEquals(0, KrakenEncounter.boatSpeedFactor(Phase.GRIPPING, 1, C));
		assertEquals(0, KrakenEncounter.boatSpeedFactor(Phase.GRIPPING, 4, C));
		assertEquals(1, KrakenEncounter.boatSpeedFactor(Phase.GRIPPING, 0, C));
	}

	@Test
	void letsTheBoatGoWhenEnded() {
		assertEquals(1, KrakenEncounter.boatSpeedFactor(Phase.ENDED, 0, C));
		assertEquals(1, KrakenEncounter.boatSpeedFactor(Phase.ENDED, 4, C));
	}
}
