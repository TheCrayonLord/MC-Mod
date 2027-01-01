package io.github.thecrayonlord.eldritchhorror.core;

/**
 * Where the stranger stands to be half hidden behind a block, and where it slips to. It hides one block beyond
 * the cover block's centre, on the line from the viewer through that centre, and peeks out to one side of there.
 * Neither spot is aligned to the block grid, so that the cover hides as much of it from every angle.
 */
public final class CoverGeometry {
	/* How far to the side of its hiding spot it leans out, in blocks. */
	private static final double PEEK_OFFSET = 0.6;

	private CoverGeometry() {
	}

	/** Positions on the ground plane, and the yaw in degrees that turns it from the peeking spot to the viewer. */
	public record Spots(double hideX, double hideZ, double peekX, double peekZ, float yawToViewer) {
	}

	/**
	 * The spots behind the cover block in the given column, as seen by a viewer outside that column.
	 * {@code leftSide} is the viewer's left.
	 */
	public static Spots behind(double viewerX, double viewerZ, int coverX, int coverZ, boolean leftSide) {
		double centreX = coverX + 0.5;
		double centreZ = coverZ + 0.5;
		double length = Math.hypot(centreX - viewerX, centreZ - viewerZ);
		double awayX = (centreX - viewerX) / length;
		double awayZ = (centreZ - viewerZ) / length;
		double hideX = centreX + awayX;
		double hideZ = centreZ + awayZ;
		double side = leftSide ? PEEK_OFFSET : -PEEK_OFFSET;
		double peekX = hideX + awayZ * side;
		double peekZ = hideZ - awayX * side;
		// A yaw of 0 faces +Z, and of 90 faces -X.
		float yaw = (float) Math.toDegrees(Math.atan2(peekX - viewerX, viewerZ - peekZ));
		return new Spots(hideX, hideZ, peekX, peekZ, yaw);
	}
}
