package io.github.thecrayonlord.eldritchhorror.core;

import java.util.Locale;

/**
 * The ways in which the screecher moves, each with its animation and the speed that it is made for, in blocks a second. At
 * that speed the feet and hands that touch something stay where they are.
 */
public enum ScreecherGait {
	IDLE(0, ScreecherBody.MAX_HEAD_YAW, ScreecherBody.MAX_HEAD_PITCH, ScreecherBody.MAX_HEAD_PITCH),
	WALK(2.55, ScreecherBody.MAX_HEAD_YAW, ScreecherBody.MAX_HEAD_PITCH, ScreecherBody.MAX_HEAD_PITCH),
	RUN(9.6, ScreecherBody.MAX_HEAD_YAW, ScreecherBody.MAX_HEAD_PITCH, ScreecherBody.MAX_HEAD_PITCH),
	FLEE(9.7, ScreecherBody.MAX_HEAD_YAW, ScreecherBody.MAX_HEAD_PITCH, ScreecherBody.MAX_HEAD_PITCH),
	/* Low down there are walls beside its head, and a ceiling above it. */
	STOOP(2.56, 40, 8, ScreecherBody.MAX_HEAD_PITCH),
	CRAWL(2.58, 30, 5, 5),
	CLIMB(2.69, ScreecherBody.MAX_HEAD_YAW, ScreecherBody.MAX_HEAD_PITCH, ScreecherBody.MAX_HEAD_PITCH);

	/** Slower than this, in blocks a second, it stands still. */
	private static final double STILL = 0.3;
	/** How many times as fast as it is made for its walk may be. Any faster, and it runs. */
	private static final double FASTEST_WALK = 2;
	/** Beyond this its limbs would only blur, as when it is moved all at once. */
	private static final double HIGHEST_RATE = 6;

	private final String animation = name().toLowerCase(Locale.ROOT);
	private final double speed;
	private final double maxYaw;
	private final double maxUp;
	private final double maxDown;

	ScreecherGait(double speed, double maxYaw, double maxUp, double maxDown) {
		this.speed = speed;
		this.maxYaw = maxYaw;
		this.maxUp = maxUp;
		this.maxDown = maxDown;
	}

	/** For one that holds itself and behaves like this, at a speed in blocks a second. */
	public static ScreecherGait of(ScreecherPosture posture, boolean climbing, boolean leaving, double speed) {
		if (posture.isLow()) {
			return posture == ScreecherPosture.STOOPED ? STOOP : CRAWL;
		}
		if (climbing) {
			return CLIMB;
		}
		if (speed < STILL) {
			return IDLE;
		}
		if (leaving) {
			return FLEE;
		}
		return speed > FASTEST_WALK * WALK.speed ? RUN : WALK;
	}

	/** The name of its animation, which loops. */
	public String animation() {
		return animation;
	}

	/** The speed that its animation is made for, in blocks a second. */
	public double speed() {
		return speed;
	}

	/** How many times as fast as it is made its animation is to run at this speed. Nothing but idling goes on at a standstill. */
	public double rate(double speed) {
		return this == IDLE ? 1 : Math.clamp(speed / this.speed, 0, HIGHEST_RATE);
	}

	/** How far it turns its head to the right of its body, in degrees, if it wants to turn it this far. */
	public double yaw(double wanted) {
		return Math.clamp(wanted, -maxYaw, maxYaw);
	}

	/** How far it bends its head down, in degrees, if it wants to bend it this far. */
	public double pitch(double wanted) {
		return Math.clamp(wanted, -maxUp, maxDown);
	}
}
