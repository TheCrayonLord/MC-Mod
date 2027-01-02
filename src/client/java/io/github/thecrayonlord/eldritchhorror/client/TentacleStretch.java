package io.github.thecrayonlord.eldritchhorror.client;

/**
 * How a tentacle is drawn out that holds a swimmer far below the surface: its bend is raised to the surface, while its
 * foot and its holding end stay where they are. So its trunk runs up to the surface, and the rest of it down to them.
 *
 * @param turns what to add to the lean of each segment from the one before it, in degrees
 * @param lengths how many times as long as at rest each segment is
 * @param widths how many times as wide
 * @param forward how far its foot is moved towards what it holds, in model units
 * @param up how far that is raised
 */
record TentacleStretch(double[] turns, double[] lengths, double[] widths, double forward, double up) {
	/** The joint that is raised the most, where the tentacle begins to bend over. Counted from 0 at its foot. */
	private static final int BEND = 8;
	/** About how high its bend stands over its own place anyway, less the block that it is to stand over the water. */
	private static final double ANYWAY = 3 * 16;
	/** The joint at the far end of the segment that holds. Beyond that it keeps its curl. */
	private static final int HELD = TentacleReach.HOLDING + 1;
	/** The first joint that is right above its own place. Those below it lean in to where the body is. */
	private static final int UPRIGHT = TentacleReach.FIRST_BENT;
	/**
	 * How high the lowest joint but the foot may be raised: to the feet of the swimmer and no higher, as all that is
	 * beside them or above has to be upright, where it can be struck. In model units from its own place.
	 */
	private static final double BESIDE_FEET = -1.0 * 16;
	/** How far forward those stay. So it does not bend at a sharp angle where they are, and can still be struck there. */
	private static final double LEANS_IN = 0.6 * 16;
	/** Where its lowest joints are while its root is drawn in, and how wide it is from each of them up. */
	private static final double[] DRAWN_IN = {-1.1 * 16, BESIDE_FEET, -0.85 * 16};
	private static final double[] TAPER = {0.35, 0.7, 1};

	/**
	 * @param turns the lean of each segment from the one before it, in degrees
	 * @param joints how high the foot of each segment is at rest, in model units
	 * @param foot how high its foot is from the tentacle's own place, in model units
	 * @param deep how far the tentacle's own place is below the surface, in model units. What can be struck of it ends
	 *             at the surface, so its bend is raised to a little over that and no farther
	 * @param rootless how much of its root is drawn in, from 0 to 1, so that it ends beside the swimmer's feet
	 */
	static TentacleStretch raising(double[] turns, double[] joints, double foot, double deep, double rootless) {
		double[] leans = new double[HELD];
		double[] forward = new double[HELD + 1];
		double[] up = new double[HELD + 1];
		up[0] = foot;
		for (int i = 0; i < HELD; i++) {
			leans[i] = turns[i] + (i == 0 ? 0 : leans[i - 1]);
			double length = joints[i + 1] - joints[i];
			forward[i + 1] = forward[i] + length * Math.sin(Math.toRadians(leans[i]));
			up[i + 1] = up[i] + length * Math.cos(Math.toRadians(leans[i]));
		}
		double[] newUp = up.clone();
		double raised = deep * deep / (deep + ANYWAY);
		double lowest = Math.min(raised * share(joints, 1, 0), Math.max(0, BESIDE_FEET - up[1]));
		for (int i = 1; i < HELD; i++) {
			newUp[i] += i <= BEND ? lowest + (raised - lowest) * share(joints, i, 1) : raised * share(joints, i, HELD);
		}
		double[] newForward = forward.clone();
		for (int i = 0; i < UPRIGHT; i++) {
			newUp[i] += rootless * Math.max(0, DRAWN_IN[i] - newUp[i]);
			newForward[i] = forwardAt(newUp[i], forward, up);
			if (i < UPRIGHT - 1) {
				newForward[i] = Math.max(newForward[i], forward[UPRIGHT] + LEANS_IN);
			}
		}
		double[] added = new double[turns.length];
		double[] lengths = new double[turns.length];
		double[] widths = new double[turns.length];
		double turnedBefore = 0;
		for (int i = 0; i < turns.length; i++) {
			double turned = 0;
			lengths[i] = 1;
			widths[i] = i < UPRIGHT ? 1 - rootless * (1 - TAPER[i]) : 1;
			if (i < HELD) {
				double along = newForward[i + 1] - newForward[i];
				double rise = newUp[i + 1] - newUp[i];
				turned = wrap(Math.toDegrees(Math.atan2(along, rise)) - leans[i]);
				lengths[i] = Math.hypot(along, rise) / (joints[i + 1] - joints[i]);
			}
			added[i] = turned - turnedBefore;
			turnedBefore = turned;
		}
		return new TentacleStretch(added, lengths, widths, newForward[0] - forward[0], newUp[0] - up[0]);
	}

	/** How far forward its root is at this height. Its joints slide up along that, and not straight up. */
	private static double forwardAt(double height, double[] forward, double[] up) {
		for (int i = 0; i < UPRIGHT; i++) {
			if (height < up[i + 1]) {
				return forward[i] + (forward[i + 1] - forward[i]) * Math.max(0, height - up[i]) / (up[i + 1] - up[i]);
			}
		}
		return forward[UPRIGHT];
	}

	/**
	 * How much of the way a joint is raised, of which there is nothing at the joint `from` and all at the bend. It is
	 * rounded a little, so that the bend does not come to a point.
	 */
	private static double share(double[] joints, int joint, int from) {
		double share = (joints[joint] - joints[from]) / (joints[BEND] - joints[from]);
		return (share + Math.sin(share * Math.PI / 2)) / 2;
	}

	private static double wrap(double degrees) {
		return degrees - 360 * Math.rint(degrees / 360);
	}
}
