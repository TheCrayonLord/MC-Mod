package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import org.junit.jupiter.api.Test;

class SmokeTest {
	@Test
	void modIdIsStable() {
		assertEquals("eldritchhorror", EldritchHorror.MOD_ID);
	}
}
