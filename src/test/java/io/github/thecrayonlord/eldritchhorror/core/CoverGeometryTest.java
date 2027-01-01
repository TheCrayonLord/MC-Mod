package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CoverGeometryTest {
	@Test
	void hidesBeyondTheCoverAndPeeksToOneSide() {
		// The viewer is level with the cover's centre, so the line between them runs along the axis.
		// Looking east, towards +X, the viewer's left is north, towards -Z.
		CoverGeometry.Spots left = CoverGeometry.behind(0, 0.5, 10, 0, true);
		assertEquals(11.5, left.hideX(), 0.001);
		assertEquals(0.5, left.hideZ(), 0.001);
		assertEquals(11.5, left.peekX(), 0.001);
		assertEquals(-0.05, left.peekZ(), 0.001);

		CoverGeometry.Spots right = CoverGeometry.behind(0, 0.5, 10, 0, false);
		assertEquals(11.5, right.hideX(), 0.001);
		assertEquals(0.5, right.hideZ(), 0.001);
		assertEquals(11.5, right.peekX(), 0.001);
		assertEquals(1.05, right.peekZ(), 0.001);
	}

	@Test
	void facesTheViewer() {
		// A yaw of 90 degrees faces -X. It turns from where it peeks, so it is a little off the axis.
		assertEquals(87.3, CoverGeometry.behind(0, 0.5, 10, 0, true).yawToViewer(), 0.1);
		assertEquals(92.7, CoverGeometry.behind(0, 0.5, 10, 0, false).yawToViewer(), 0.1);
		// And -90 faces +X.
		assertEquals(-92.7, CoverGeometry.behind(0, 0.5, -11, 0, true).yawToViewer(), 0.1);
	}

	/**
	 * Angles are in degrees from +X towards +Z. The offsets are half the width that the cover block
	 * shows at that angle, and 0.05 more.
	 */
	@ParameterizedTest
	@CsvSource({
			"0, true, 0.55", "90, false, 0.55", "45, true, 0.757", "45, false, 0.757", "225, true, 0.757",
			"30, true, 0.733", "30, false, 0.733", "60, true, 0.733", "60, false, 0.733",
			"120, true, 0.733", "210, false, 0.733", "330, true, 0.733"})
	void peeksJustPastTheCoverAtAnyAngle(double angle, boolean leftSide, double offset) {
		double awayX = Math.cos(Math.toRadians(angle));
		double awayZ = Math.sin(Math.toRadians(angle));
		// Ten blocks back from the centre of the cover block in the column at (3, -7).
		double centreX = 3.5;
		double centreZ = -6.5;
		double viewerX = centreX - 10 * awayX;
		double viewerZ = centreZ - 10 * awayZ;
		CoverGeometry.Spots spots = CoverGeometry.behind(viewerX, viewerZ, 3, -7, leftSide);

		assertEquals(0, offLine(awayX, awayZ, spots.hideX() - centreX, spots.hideZ() - centreZ), 0.001);
		assertEquals(1, Math.hypot(spots.hideX() - centreX, spots.hideZ() - centreZ), 0.001);
		// Negative is to the viewer's left.
		assertEquals(leftSide ? -offset : offset,
				offLine(awayX, awayZ, spots.peekX() - centreX, spots.peekZ() - centreZ), 0.001);
		assertEquals(offset, Math.hypot(spots.peekX() - spots.hideX(), spots.peekZ() - spots.hideZ()), 0.001);
	}

	/** How far the offset is to the side of the unit direction. */
	private static double offLine(double awayX, double awayZ, double x, double z) {
		return awayX * z - awayZ * x;
	}
}
