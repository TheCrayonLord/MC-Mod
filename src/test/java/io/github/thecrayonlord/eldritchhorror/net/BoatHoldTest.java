package io.github.thecrayonlord.eldritchhorror.net;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.thecrayonlord.eldritchhorror.client.BoatHold;
import org.junit.jupiter.api.Test;

class BoatHoldTest {
	private final BoatHold hold = new BoatHold();

	@Test
	void hindersNoBoatUntilTold() {
		assertEquals(1, hold.factor(0));
		assertEquals(1, hold.factor(7));
	}

	@Test
	void hindersOnlyTheBoatItWasToldOf() {
		hold.accept(new BoatHoldPayload(7, 0.4F));
		assertEquals(0.4F, hold.factor(7));
		assertEquals(1, hold.factor(8));
	}

	@Test
	void theLastWordCounts() {
		hold.accept(new BoatHoldPayload(7, 0.4F));
		hold.accept(new BoatHoldPayload(7, 0));
		assertEquals(0, hold.factor(7));
		hold.accept(new BoatHoldPayload(8, 0.5F));
		assertEquals(1, hold.factor(7));
		assertEquals(0.5F, hold.factor(8));
	}

	@Test
	void isForgottenOnceTheBoatIsFree() {
		hold.accept(new BoatHoldPayload(7, 0));
		hold.accept(new BoatHoldPayload(7, 1));
		assertEquals(1, hold.factor(7));
	}

	/** The player may be in another boat by the time the first is let go. */
	@Test
	void anotherBoatsFreedomDoesNotFreeThisOne() {
		hold.accept(new BoatHoldPayload(8, 0));
		hold.accept(new BoatHoldPayload(7, 1));
		assertEquals(0, hold.factor(8));
	}

	@Test
	void isForgottenOnLeavingTheWorld() {
		hold.accept(new BoatHoldPayload(7, 0));
		hold.forget();
		assertEquals(1, hold.factor(7));
	}

	@Test
	void isForgottenWhenTheBoatIsGone() {
		hold.accept(new BoatHoldPayload(7, 0));
		hold.tick(id -> id == 7);
		assertEquals(0, hold.factor(7));
		hold.tick(id -> false);
		assertEquals(1, hold.factor(7));
	}
}
