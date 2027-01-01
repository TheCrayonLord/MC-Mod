package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PhantomRulesTest {
	private static final PhantomRules RULES = new PhantomRules(6, 40, 400);

	@Test
	void staysWhileLeftAlone() {
		assertFalse(RULES.vanishes(20, 0, 0, false));
		assertFalse(RULES.vanishes(6.01, 39, 399, false));
	}

	@Test
	void vanishesWhenApproached() {
		assertTrue(RULES.vanishes(6, 0, 1, false));
		assertTrue(RULES.vanishes(0, 0, 1, false));
	}

	@Test
	void vanishesWhenHitFromAnyDistance() {
		assertTrue(RULES.vanishes(32, 0, 1, true));
	}

	@Test
	void vanishesWhenStaredAt() {
		assertTrue(RULES.vanishes(20, 40, 40, false));
	}

	@Test
	void vanishesAtTheEndOfItsLifetime() {
		assertTrue(RULES.vanishes(20, 0, 400, false));
	}

	@Test
	void aStareMustNotBeBroken() {
		assertEquals(1, PhantomRules.ticksStared(0, true));
		assertEquals(40, PhantomRules.ticksStared(39, true));
		assertEquals(0, PhantomRules.ticksStared(39, false));
	}
}
