package io.github.thecrayonlord.eldritchhorror.client;

/**
 * How a tentacle is drawn out that holds a swimmer far below the surface: its bend is raised to the surface, while its
 * foot and its holding end stay where they are. So its trunk runs up to the surface, and the rest of it down to them.
 *
 * @param turns what to add to the lean of each segment from the one before it, in degrees
 * @param lengths how many times as long as at rest each segment is
 */
record TentacleStretch(double[] turns, double[] lengths) {
	/** The joint that is raised the most, where the tentacle begins to bend over. Counted from 0 at its foot. */
	private static final int BEND = 8;
	/** About how high its bend stands over its own place anyway, less the block that it is to stand over the water. */
	private static final double ANYWAY = 3 * 16;
	/** The joint at the far end of the segment that holds. Beyond that it keeps its curl. */
	private static final int HELD = TentacleReach.HOLDING + 1;

	/**
	 * @param turns the lean of each segment from the one before it, in degrees
	 * @param joints how high the foot of each segment is at rest, in model units
	 * @param deep how far the tentacle's own place is below the surface, in model units. What can be struck of it ends
	 *             at the surface, so its bend is raised to a little over that and no farther
	 */
	static TentacleStretch raising(double[] turns, double[] joints, double deep) {
		double raised = deep * deep / (deep + ANYWAY);
		double[] added = new double[turns.length];
		double[] lengths = new double[turns.length];
		double lean = 0;
		double turnedBefore = 0;
		for (int i = 0; i < turns.length; i++) {
			lean += turns[i];
			lengths[i] = 1;
			double turned = 0;
			if (i < HELD) {
				double length = joints[i + 1] - joints[i];
				double forward = length * Math.sin(Math.toRadians(lean));
				double up = length * Math.cos(Math.toRadians(lean)) + raised * (share(joints, i + 1) - share(joints, i));
				turned = wrap(Math.toDegrees(Math.atan2(forward, up)) - lean);
				lengths[i] = Math.hypot(forward, up) / length;
			}
			added[i] = turned - turnedBefore;
			turnedBefore = turned;
		}
		return new TentacleStretch(added, lengths);
	}

	/** How much of the way a joint is raised. It is rounded a little, so that the bend does not come to a point. */
	private static double share(double[] joints, int joint) {
		int from = joint <= BEND ? 0 : HELD;
		double share = (joints[joint] - joints[from]) / (joints[BEND] - joints[from]);
		return (share + Math.sin(share * Math.PI / 2)) / 2;
	}

	private static double wrap(double degrees) {
		return degrees - 360 * Math.rint(degrees / 360);
	}
}
