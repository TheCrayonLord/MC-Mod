package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.thecrayonlord.eldritchhorror.client.ShadeCutter.Boat;
import io.github.thecrayonlord.eldritchhorror.client.ShadeCutter.Corner;
import java.util.List;
import org.junit.jupiter.api.Test;

class ShadeCutterTest {
	private static final double BOAT_AREA = 30 / 16.0 * 18 / 16.0;
	/** Its texture runs along with it, so that `u` is `x` and `v` is `z`. */
	private static final List<Corner> SHADE = List.of(new Corner(-3, 1, -3, -3, -3), new Corner(3, 1, -3, 3, -3),
			new Corner(3, 1, 3, 3, 3), new Corner(-3, 1, 3, -3, 3));

	@Test
	void leavesAShadeWithoutBoatsAsItIs() {
		assertEquals(List.of(SHADE), ShadeCutter.cut(SHADE, List.of()));
		assertEquals(36, area(ShadeCutter.cut(SHADE, List.of(new Boat(9, 0, 20)))), 1e-9);
	}

	/** All of the rest is still there, only once, and its texture where it was. */
	@Test
	void cutsOutJustTheBoat() {
		for (double yaw : new double[] {0, 30, 90, -135}) {
			List<List<Corner>> left = ShadeCutter.cut(SHADE, List.of(new Boat(0.5, -0.25, yaw)));
			assertEquals(36 - BOAT_AREA, area(left), 1e-9);
			for (List<Corner> piece : left) {
				for (Corner corner : piece) {
					assertEquals(corner.x(), corner.u(), 1e-9);
					assertEquals(corner.z(), corner.v(), 1e-9);
				}
			}
		}
		assertEquals(36 - 2 * BOAT_AREA, area(ShadeCutter.cut(SHADE, List.of(new Boat(-1.5, 0, 0), new Boat(1.5, 0, 45)))), 1e-9);
	}

	/** A yaw of 0 is along z. */
	@Test
	void cutsItAlongTheBoat() {
		double[] beside = ShadeCutter.cut(SHADE, List.of(new Boat(0, 0, 0))).stream().flatMap(List::stream)
				.filter(corner -> Math.abs(corner.x()) < 2.9 && Math.abs(corner.z()) < 2.9).mapToDouble(Corner::z).toArray();
		assertTrue(beside.length > 0);
		for (double z : beside) {
			assertEquals(15 / 16.0, Math.abs(z), 1e-9);
		}
	}

	@Test
	void nothingIsLeftInsideABoat() {
		List<Corner> small = SHADE.stream().map(c -> new Corner(c.x() / 10, 1, c.z() / 10, 0, 0)).toList();
		assertTrue(ShadeCutter.cut(small, List.of(new Boat(0, 0, 70))).isEmpty());
	}

	private static double area(List<List<Corner>> pieces) {
		double area = 0;
		for (List<Corner> piece : pieces) {
			double twice = 0;
			for (int i = 0; i < piece.size(); i++) {
				Corner one = piece.get(i);
				Corner other = piece.get((i + 1) % piece.size());
				twice += one.x() * other.z() - other.x() * one.z();
			}
			area += Math.abs(twice) / 2;
		}
		return area;
	}
}
