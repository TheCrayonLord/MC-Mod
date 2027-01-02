package io.github.thecrayonlord.eldritchhorror.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SwimmerHoldPayloadTest {
	private static final SwimmerHoldPayload HOLD = new SwimmerHoldPayload(true, new Vec3(10, 50, 10), 0.25);

	@Test
	void pullsDownNoFasterThanTold() {
		assertEquals(new Vec3(0, -0.25, 0), HOLD.step(new Vec3(10, 60, 10)));
	}

	@Test
	void pullsStraightToThePlaceFromWhereverTheyAre() {
		Vec3 step = HOLD.step(new Vec3(7, 54, 10));
		assertEquals(0.15, step.x, 1e-9);
		assertEquals(-0.2, step.y, 1e-9);
		assertEquals(0, step.z);
		assertEquals(new Vec3(0, 0.25, 0), HOLD.step(new Vec3(10, 40, 10)), "up, for a diver who is below it");
	}

	@Test
	void comesToRestThere() {
		assertEquals(new Vec3(0, 0, 0), HOLD.step(HOLD.place()));
		assertEquals(0.1, HOLD.step(new Vec3(9.9, 50.1, 10)).x, 1e-9);
		assertEquals(-0.1, HOLD.step(new Vec3(9.9, 50.1, 10)).y, 1e-9);
	}

	@Test
	void keepsThemWhereTheyAreUntilItPulls() {
		assertEquals(0, new SwimmerHoldPayload(true, HOLD.place(), 0).step(new Vec3(10, 60, 10)).length());
	}

	@Test
	void freeHoldsNobody() {
		assertTrue(HOLD.holds());
		assertFalse(SwimmerHoldPayload.FREE.holds());
	}
}
