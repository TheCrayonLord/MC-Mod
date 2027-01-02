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
	/** How many ticks one tentacle takes to crush a boat, and how far it is a tick before that. */
	private static final int CRUSH_TICKS = C.kraken().crushSeconds() * 20;
	private static final double ALMOST = (CRUSH_TICKS - 1) / 20.0;
	private static final int DEEP = 20;
	private static final int SHALLOW = 19;
	private static final double HERE = 0;
	private static final double AWAY = 24;

	private static State in(Phase phase) {
		return new State(phase, 0, 0, 0, End.NONE);
	}

	/** One tick with the boat ridden, in its place over deep water, and all four tentacles alive and holding it. */
	private static State tick(State s, int gripping) {
		return KrakenEncounter.next(s, true, true, DEEP, 4, 4, gripping, HERE, C);
	}

	/** One tick with all four tentacles alive and the boat out of reach of them all. */
	private static State unheldTick(State s, double distance) {
		return KrakenEncounter.next(s, true, true, DEEP, 4, 0, 0, distance, C);
	}

	private static State ticks(State s, int count, int gripping) {
		for (int i = 0; i < count; i++) {
			s = tick(s, gripping);
		}
		return s;
	}

	private static State ended(End end, double crush) {
		return new State(Phase.ENDED, 0, crush, 0, end);
	}

	@ParameterizedTest
	@EnumSource(names = {"STIRRING", "RISING", "GRIPPING"})
	void endsWhenTheBoatIsGone(Phase phase) {
		assertEquals(ended(End.BOAT_GONE, 0), KrakenEncounter.next(in(phase), false, false, DEEP, 4, 4, 4, HERE, C));
	}

	@Test
	void stirsForAWhileAndThenRises() {
		State s = ticks(in(Phase.STIRRING), 8 * 20 - 1, 0);
		assertEquals(new State(Phase.STIRRING, 159, 0, 0, End.NONE), s);
		assertEquals(in(Phase.RISING), tick(s, 0));
	}

	@Test
	void shallowWaterEndsTheStirring() {
		assertEquals(ended(End.SHALLOWS, 0),
				KrakenEncounter.next(in(Phase.STIRRING), true, true, SHALLOW, 0, 0, 0, HERE, C));
	}

	@Test
	void shallowWaterOnTheLastStirringTickStillEndsIt() {
		State last = new State(Phase.STIRRING, 159, 0, 0, End.NONE);
		assertEquals(ended(End.SHALLOWS, 0), KrakenEncounter.next(last, true, true, SHALLOW, 0, 0, 0, HERE, C));
	}

	@ParameterizedTest
	@EnumSource(names = {"RISING", "GRIPPING"})
	void shallowWaterIsNoEscapeOnceItRises(Phase phase) {
		assertEquals(phase, KrakenEncounter.next(in(phase), true, true, 0, 4, 4, 1, HERE, C).phase());
	}

	@Test
	void risesForAWhileAndThenGrips() {
		State s = ticks(in(Phase.RISING), 2 * 20 - 1, 0);
		assertEquals(new State(Phase.RISING, 39, 0, 0, End.NONE), s);
		assertEquals(in(Phase.GRIPPING), tick(s, 0));
	}

	@Test
	void oneTentacleCrushesInTheWholeTime() {
		State s = ticks(in(Phase.GRIPPING), CRUSH_TICKS - 1, 1);
		assertEquals(Phase.GRIPPING, s.phase());
		assertEquals(CRUSH_TICKS - 1, s.ticksInPhase());
		assertEquals(ALMOST, s.crush(), 1e-6);
		s = tick(s, 1);
		assertEquals(Phase.ENDED, s.phase());
		assertEquals(End.CRUSHED, s.end());
	}

	@Test
	void threeTentaclesCrushInAThirdOfTheTime() {
		State s = ticks(in(Phase.GRIPPING), Math.ceilDiv(CRUSH_TICKS, 3) - 1, 3);
		assertEquals(Phase.GRIPPING, s.phase());
		assertEquals(End.CRUSHED, tick(s, 3).end());
	}

	@ParameterizedTest
	@EnumSource(names = {"RISING", "GRIPPING"})
	void endsWhenEveryTentacleIsCut(Phase phase) {
		assertEquals(ended(End.ALL_CUT, 5),
				KrakenEncounter.next(new State(phase, 7, 5, 0, End.NONE), true, true, DEEP, 0, 0, 0, HERE, C));
	}

	@Test
	void aBoatThatIsGoneIsNotSavedByTheCuttingOfTheLast() {
		assertEquals(ended(End.BOAT_GONE, 5), KrakenEncounter.next(new State(Phase.GRIPPING, 7, 5, 0, End.NONE),
				false, false, DEEP, 0, 0, 0, HERE, C));
	}

	@Test
	void theLastTentacleCrushesTheBoatOnlyWhileItStillGrips() {
		State almost = new State(Phase.GRIPPING, CRUSH_TICKS - 1, ALMOST, 0, End.NONE);
		assertEquals(End.CRUSHED, KrakenEncounter.next(almost, true, true, DEEP, 1, 1, 1, HERE, C).end());
		assertEquals(End.ALL_CUT, KrakenEncounter.next(almost, true, true, DEEP, 0, 0, 0, HERE, C).end());
	}

	@ParameterizedTest
	@EnumSource(names = {"RISING", "GRIPPING"})
	void aBoatThatNoneHoldsGetsAwayAtOnceWhenFarOff(Phase phase) {
		assertEquals(ended(End.ESCAPED, 0), unheldTick(in(phase), AWAY));
		assertEquals(phase, unheldTick(in(phase), AWAY - 0.01).phase());
	}

	@Test
	void aHeldBoatIsNotAwayHoweverFarOff() {
		assertEquals(Phase.GRIPPING,
				KrakenEncounter.next(in(Phase.GRIPPING), true, true, DEEP, 4, 1, 0, AWAY, C).phase());
	}

	/** So that none goes on for ever with a boat that no tentacle can reach. The count runs on from phase to phase. */
	@Test
	void aBoatThatNoneHoldsForTheWholeTimeGetsAway() {
		State s = in(Phase.RISING);
		for (int i = 1; i < 10 * 20; i++) {
			s = unheldTick(s, HERE);
			assertEquals(i, s.ticksUnheld());
			assertEquals(End.NONE, s.end());
		}
		assertEquals(Phase.GRIPPING, s.phase());
		assertEquals(ended(End.ESCAPED, 0), unheldTick(s, HERE));
	}

	@Test
	void beingHeldAgainStartsTheTimeAnew() {
		State s = new State(Phase.GRIPPING, 300, 0, 199, End.NONE);
		State held = KrakenEncounter.next(s, true, true, DEEP, 4, 1, 0, HERE, C);
		assertEquals(0, held.ticksUnheld());
		assertEquals(1, unheldTick(held, HERE).ticksUnheld());
	}

	@Test
	void nothingIsUnheldBeforeTheyRise() {
		assertEquals(0, unheldTick(in(Phase.STIRRING), HERE).ticksUnheld());
	}

	@Test
	void anEndIsFinal() {
		State s = ended(End.SHALLOWS, 3);
		assertSame(s, KrakenEncounter.next(s, false, false, 0, 0, 0, 0, AWAY, C));
		assertSame(s, KrakenEncounter.next(s, true, true, DEEP, 4, 4, 4, HERE, C));
	}

	/** Leaving the boat gives it up. */
	@ParameterizedTest
	@EnumSource(Phase.class)
	void aRiderMakesNoDifference(Phase phase) {
		State s = new State(phase, 39, ALMOST, 0, End.NONE);
		for (int depth : new int[] {SHALLOW, DEEP}) {
			for (int gripping : new int[] {0, 1}) {
				assertEquals(KrakenEncounter.next(s, true, true, depth, 4, gripping, gripping, AWAY, C),
						KrakenEncounter.next(s, true, false, depth, 4, gripping, gripping, AWAY, C));
			}
		}
	}

	@Test
	void onlySlowsTheBoatWhileItStirs() {
		assertEquals(0.4, KrakenEncounter.boatSpeedFactor(Phase.STIRRING, 0, C));
	}

	/** The rise is the grab: a boat that rows on from then on must not get away. */
	@ParameterizedTest
	@EnumSource(names = {"RISING", "GRIPPING"})
	void holdsTheBoatFromTheFirstRisingTickWhileAnyHolds(Phase phase) {
		assertEquals(0, KrakenEncounter.boatSpeedFactor(phase, 1, C));
		assertEquals(0, KrakenEncounter.boatSpeedFactor(phase, 4, C));
		assertEquals(0.4, KrakenEncounter.boatSpeedFactor(phase, 0, C));
	}

	@Test
	void letsTheBoatGoWhenEnded() {
		assertEquals(1, KrakenEncounter.boatSpeedFactor(Phase.ENDED, 0, C));
		assertEquals(1, KrakenEncounter.boatSpeedFactor(Phase.ENDED, 4, C));
	}
}
