package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class TentacleGripTest {
	private static final Vec3 BOAT = new Vec3(0, -0.35, 4);
	private static final Vec3 SWIMMER = new Vec3(3, -1.2, 0);

	/** Whoever swims about near the boat, as its riders do once it is crushed. */
	@Test
	void oneForABoatLiesOnItsSide() {
		TentacleGrip grip = TentacleGrip.on(BOAT, null, 0);
		assertEquals(4 - TentacleGrip.BOAT_SIDE, grip.forward(), 1e-9);
		assertEquals(-0.35 + TentacleGrip.BOAT_RIM, grip.height(), 1e-9);
		assertEquals(0, grip.aside());
	}

	/** Its end is beside the swimmer, as far from them as it is meant to be and at the height of their waist. */
	@Test
	void oneForASwimmerLiesBesideThem() {
		TentacleGrip grip = TentacleGrip.on(BOAT, SWIMMER, 1);
		double angle = Math.toRadians(grip.aside());
		assertEquals(3, grip.forward() * Math.cos(angle), 1e-9);
		assertEquals(TentacleGrip.BESIDE_SWIMMER, grip.forward() * Math.sin(angle), 1e-9);
		assertEquals(-1.2 + TentacleGrip.SWIMMER_WAIST, grip.height(), 1e-9);
	}

	@Test
	void goesFromTheOneToTheOtherWithoutALeap() {
		assertEquals(TentacleGrip.on(BOAT, null, 0), TentacleGrip.on(BOAT, SWIMMER, 0));
		TentacleGrip before = TentacleGrip.on(BOAT, SWIMMER, 0);
		for (int tick = 1; tick <= 8; tick++) {
			TentacleGrip now = TentacleGrip.on(BOAT, SWIMMER, tick / 8.0);
			assertTrue(Math.abs(now.forward() - before.forward()) < 0.25 && Math.abs(now.height() - before.height()) < 0.25
					&& Math.abs(now.aside() - before.aside()) < 2, "from " + before + " to " + now);
			before = now;
		}
	}
}
