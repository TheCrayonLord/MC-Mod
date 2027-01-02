package io.github.thecrayonlord.eldritchhorror.core;

import io.github.thecrayonlord.eldritchhorror.core.settings.KrakenSettings;

/**
 * How much room the kraken's body takes, in blocks from the middle of its crown of arms, where its beak is. The model
 * that {@code tools/make_kraken_assets.py} writes keeps within this.
 */
public final class KrakenBody {
	/** How far the end of its mantle is from its beak. */
	public static final double LENGTH = 14;
	/** How far its mantle reaches to either side, where it is the broadest. */
	public static final double HALF_WIDTH = 4;
	/** How far any of it is below its beak while that is turned to its prey. */
	public static final double BELOW = 6;
	/** The same while it swims, stretched out level. */
	public static final double BELOW_SWIMMING = 3;
	/** How far off its beak the tentacles grow from its crown. */
	public static final double RIM = 1.6;
	/** It stays this far clear of the sea bed. */
	private static final double CLEAR_OF_BED = 1;
	/** How near to the surface its beak may come where there is less water than it needs. */
	private static final double SHALLOWEST = 3;

	private KrakenBody() {
	}

	/** The lowest that its beak can be over a bed of this height, turned to its prey or swimming. */
	public static double lowestOver(double bed, double below) {
		return bed + CLEAR_OF_BED + below;
	}

	/**
	 * How high its beak is while it takes its prey.
	 *
	 * @param bed how high the sea bed is, where it is the highest under any part of it
	 */
	public static double beakHeight(double surface, double bed, HorrorConfig c) {
		return Math.min(surface - SHALLOWEST, Math.max(surface - c.kraken().beakDepth(), lowestOver(bed, BELOW)));
	}

	/** How high its beak is while it passes, this far below its prey where there is the room. */
	public static double passingHeight(double prey, double surface, double bed, HorrorConfig c) {
		return Math.min(surface - SHALLOWEST, Math.max(prey - c.kraken().shadowDepth(), lowestOver(bed, BELOW_SWIMMING)));
	}

	/** Whether all of it can pass over such a bed without its beak coming nearer to the surface than it may. */
	public static boolean canPassOver(double surface, double bed) {
		return surface - lowestOver(bed, BELOW_SWIMMING) >= SHALLOWEST;
	}

	/** Whether all of it has room over such a bed without its beak coming nearer to the surface than that may be set. */
	public static boolean hasRoom(double surface, double bed) {
		return surface - lowestOver(bed, BELOW) >= KrakenSettings.MIN_KRAKEN_BEAK_DEPTH;
	}
}
