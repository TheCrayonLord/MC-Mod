package io.github.thecrayonlord.eldritchhorror.core.settings;

/** The checks and limits that several groups of settings share. */
final class Limits {
	static final int MAX_STACK = 64;
	/* A real day. Counted in ticks, a time much longer than this would overflow. */
	static final int MAX_SECONDS = 24 * 60 * 60;
	/* For distances that are only compared with others, or that sounds carry. */
	static final int MAX_RADIUS = 1024;
	/* For distances over which a creature looks for a path or for animals, or has to be in land that is loaded. */
	static final int MAX_RANGE = 128;
	/* Places for a creature to appear are looked for block by block, at any height if underground. */
	static final int MAX_SEARCH_RADIUS = 32;

	private Limits() {
	}

	static int positive(int value, int fallback) {
		return positive(value, Integer.MAX_VALUE, fallback);
	}

	static int positive(int value, int max, int fallback) {
		return value > 0 && value <= max ? value : fallback;
	}

	static double positive(double value, double fallback) {
		return positive(value, Double.MAX_VALUE, fallback);
	}

	static double positive(double value, double max, double fallback) {
		return value > 0 && value <= max ? value : fallback;
	}

	static int notNegative(int value, int fallback) {
		return notNegative(value, Integer.MAX_VALUE, fallback);
	}

	static int notNegative(int value, int max, int fallback) {
		return value >= 0 && value <= max ? value : fallback;
	}

	static double notNegative(double value, double fallback) {
		return notNegative(value, Double.MAX_VALUE, fallback);
	}

	static double notNegative(double value, double max, double fallback) {
		return value >= 0 && value <= max ? value : fallback;
	}

	static int between(int value, int min, int max, int fallback) {
		return value >= min && value <= max ? value : fallback;
	}

	static double between(double value, double min, double max, double fallback) {
		return value >= min && value <= max ? value : fallback;
	}
}
