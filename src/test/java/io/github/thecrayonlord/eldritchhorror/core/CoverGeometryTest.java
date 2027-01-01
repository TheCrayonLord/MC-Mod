package io.github.thecrayonlord.eldritchhorror.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CoverGeometryTest {
	@Test
	void hidesBeyondTheCoverAndPeeksToOneSide() {
		// Looking east, towards +X, the viewer's left is north, towards -Z.
		CoverGeometry.Spots left = CoverGeometry.behind(0, 0, 10, 0, true);
		assertEquals(11.5, left.hideX(), 0.01);
		assertEquals(0.5, left.hideZ(), 0.01);
		assertEquals(11.5, left.peekX(), 0.05);
		assertEquals(-0.1, left.peekZ(), 0.01);

		CoverGeometry.Spots right = CoverGeometry.behind(0, 0, 10, 0, false);
		assertEquals(11.5, right.hideX(), 0.01);
		assertEquals(0.5, right.hideZ(), 0.01);
		assertEquals(11.5, right.peekX(), 0.05);
		assertEquals(1.1, right.peekZ(), 0.01);
	}

	@Test
	void facesTheViewer() {
		// A yaw of 90 degrees faces -X. It turns from where it peeks, so it is a little off the axis.
		assertEquals(89.5, CoverGeometry.behind(0, 0, 10, 0, true).yawToViewer(), 0.1);
		assertEquals(95.5, CoverGeometry.behind(0, 0, 10, 0, false).yawToViewer(), 0.1);
		// And -90 faces +X.
		assertEquals(-95.5, CoverGeometry.behind(0, 0, -11, 0, true).yawToViewer(), 0.1);
	}

	@Test
	void staysInLineOnADiagonal() {
		double viewer = 0.5;
		CoverGeometry.Spots spots = CoverGeometry.behind(viewer, viewer, -6, -6, true);
		assertEquals(-6.5, spots.hideX(), 0.01);
		assertEquals(-6.5, spots.hideZ(), 0.01);
		// The distance of the hiding spot from the line through the viewer and the cover's centre.
		double coverX = -5.5 - viewer;
		double coverZ = -5.5 - viewer;
		double offLine = Math.abs(coverX * (spots.hideZ() - viewer) - coverZ * (spots.hideX() - viewer))
				/ Math.hypot(coverX, coverZ);
		assertEquals(0, offLine, 0.01);
		assertEquals(0.6, Math.hypot(spots.peekX() - spots.hideX(), spots.peekZ() - spots.hideZ()), 0.01);
	}
}
