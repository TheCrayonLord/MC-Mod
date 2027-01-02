package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WardingFloatRulesTest {
	private static final HorrorConfig C = HorrorConfig.defaults();
	private static final int ALL = 20 * 60 * 20;

	@Test
	void isSpentOnceItsTimeIsUp() {
		assertFalse(WardingFloatRules.isSpent(0, C));
		assertFalse(WardingFloatRules.isSpent(ALL - 1, C));
		assertTrue(WardingFloatRules.isSpent(ALL, C));
		assertTrue(WardingFloatRules.isSpent(Integer.MAX_VALUE, C));
	}

	@Test
	void shinesLessInThreeSteps() {
		assertEquals(3, WardingFloatRules.shine(0, C));
		assertEquals(3, WardingFloatRules.shine(ALL / 3 - 1, C));
		assertEquals(2, WardingFloatRules.shine(ALL / 3, C));
		assertEquals(2, WardingFloatRules.shine(2 * ALL / 3 - 1, C));
		assertEquals(1, WardingFloatRules.shine(2 * ALL / 3, C));
		assertEquals(1, WardingFloatRules.shine(ALL - 1, C));
		assertEquals(0, WardingFloatRules.shine(ALL, C));
	}
}
