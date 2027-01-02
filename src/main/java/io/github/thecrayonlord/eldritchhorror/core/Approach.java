package io.github.thecrayonlord.eldritchhorror.core;

/**
 * Takes something towards a value step by step. To be used in place of the game's own {@code Mth.approach} and
 * {@code approachDegrees}: these throw when something is at minus zero and wanted at zero, as an angle straight ahead can
 * be, and what an entity throws in its tick stops the server.
 */
public final class Approach {
	private Approach() {
	}

	/** The next value, which is never minus zero. Without a target it stays as it is, and from no number it is there at once. */
	public static float value(float current, float target, float step) {
		float next;
		if (Float.isNaN(target)) {
			next = current;
		} else if (current < target) {
			next = Math.min(current + step, target);
		} else if (current > target) {
			next = Math.max(current - step, target);
		} else {
			next = target;
		}
		// Minus zero and zero make zero.
		return next + 0F;
	}

	/** As above for a direction, in degrees, the shorter way round. It can go beyond a full turn. */
	public static float degrees(float current, float target, float step) {
		if (Float.isNaN(current)) {
			return value(current, target, step);
		}
		float way = (target - current) % 360;
		if (way >= 180) {
			way -= 360;
		} else if (way < -180) {
			way += 360;
		}
		return value(current, current + way, step);
	}
}
