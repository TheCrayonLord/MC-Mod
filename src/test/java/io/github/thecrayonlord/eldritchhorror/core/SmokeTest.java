package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import org.junit.jupiter.api.Test;

class SmokeTest {
	@Test
	void modIdIsStable() {
		assertTrue("eldritchhorror".equals(EldritchHorror.MOD_ID));
	}
}
