package io.github.thecrayonlord.eldritchhorror.client;

/**
 * How a tentacle that is bent in some way has to be bent on to lie on a boat wherever that is. What of it can bend is
 * turned the same share of the way to level, or away from that for a boat that is nearer, and then the whole is
 * lifted or lowered. {@code reach} in {@code tools/make_kraken_assets.py} does the same.
 *
 * <p>A lean is how far a segment is from upright, in degrees: at 90 it points at the boat, and at 180 down.
 *
 * @param turns what to add to the lean of each segment from the one before it
 * @param lift how much higher the whole has to be, in model units
 */
record TentacleReach(double[] turns, double lift) {
	/**
	 * The first segment that can bend, counted from 0. Its foot is always right under where the tentacle stands. Those
	 * below it are its root, which {@link TentacleShape} lays from there to the crown of the body.
	 */
	static final int FIRST_BENT = 8;
	/** The segment whose far end lies on the boat. What comes after it keeps its curl. */
	static final int HOLDING = 21;
	private static final int STEPS = 20;
	/**
	 * Where it lies on the boat: on the side nearest to it, this far from the boat's middle and this high above the
	 * boat's own place, in blocks. Any nearer, and its tip would be in the rider.
	 */
	static final double BOAT_SIDE = 0.95;
	static final double BOAT_RIM = 0.8;

	/**
	 * For a boat that is too far off, it stretches out as far as it goes.
	 *
	 * @param turns the lean of each segment from the one before it
	 * @param joints how high the foot of each segment is at rest, in model units
	 * @param forward how far towards the boat the holding end is to be
	 * @param height how high it is to be
	 */
	static TentacleReach towards(double[] turns, double[] joints, double forward, double height) {
		double[] leans = turns.clone();
		for (int i = 1; i < leans.length; i++) {
			leans[i] += leans[i - 1];
		}
		double low = -1;
		double high = 1;
		for (int step = 0; step < STEPS; step++) {
			double share = (low + high) / 2;
			if (end(levelled(leans, share), joints)[0] < forward) {
				low = share;
			} else {
				high = share;
			}
		}
		double[] bent = levelled(leans, (low + high) / 2);
		double[] added = new double[turns.length];
		for (int i = 0; i < added.length; i++) {
			added[i] = bent[i] - leans[i] - (i == 0 ? 0 : bent[i - 1] - leans[i - 1]);
		}
		return new TentacleReach(added, height - end(bent, joints)[1]);
	}

	private static double[] levelled(double[] leans, double share) {
		double[] bent = leans.clone();
		for (int i = FIRST_BENT; i <= HOLDING; i++) {
			bent[i] += share * (90 - leans[i]);
		}
		for (int i = HOLDING + 1; i < bent.length; i++) {
			bent[i] += bent[HOLDING] - leans[HOLDING];
		}
		return bent;
	}

	/** How far forward and how high the holding end is. */
	private static double[] end(double[] leans, double[] joints) {
		double forward = 0;
		double height = joints[0];
		for (int i = 0; i <= HOLDING; i++) {
			double length = joints[i + 1] - joints[i];
			forward += i < FIRST_BENT ? 0 : length * Math.sin(Math.toRadians(leans[i]));
			height += length * Math.cos(Math.toRadians(leans[i]));
		}
		return new double[] {forward, height};
	}
}
