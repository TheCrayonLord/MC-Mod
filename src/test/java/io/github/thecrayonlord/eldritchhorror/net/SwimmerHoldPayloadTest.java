package io.github.thecrayonlord.eldritchhorror.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SwimmerHoldPayloadTest {
	private static final SwimmerHoldPayload HOLD = new SwimmerHoldPayload(new Vec3(10, 50, 10), 0.25);

	@Test
	void pullsDownNoFasterThanTold() {
		assertEquals(new Vec3(0, -0.25, 0), HOLD.step(new Vec3(10, 60, 10)));
	}

	@Test
	void pullsToTheSideAndDownAtOnce() {
		Vec3 step = HOLD.step(new Vec3(7, 60, 6));
		assertEquals(0.25, step.horizontalDistance(), 1e-9);
		assertEquals(-0.25, step.y);
		assertEquals(0.15, step.x, 1e-9);
	}

	@Test
	void comesToRestThere() {
		assertEquals(new Vec3(0, 0, 0), HOLD.step(HOLD.place()));
		assertEquals(0.1, HOLD.step(new Vec3(9.9, 50.1, 10)).x, 1e-9);
		assertEquals(-0.1, HOLD.step(new Vec3(9.9, 50.1, 10)).y, 1e-9);
	}

	@Test
	void liftsNobody() {
		assertEquals(0, HOLD.step(new Vec3(10, 48, 10)).y);
	}

	@Test
	void freeHoldsNobody() {
		assertTrue(HOLD.holds());
		assertFalse(SwimmerHoldPayload.FREE.holds());
	}
}
