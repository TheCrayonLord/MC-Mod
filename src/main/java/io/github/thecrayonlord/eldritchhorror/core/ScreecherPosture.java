package io.github.thecrayonlord.eldritchhorror.core;

import java.util.Optional;

/** How the screecher holds itself, from the tallest to the lowest, and the room that it takes, in blocks. */
public enum ScreecherPosture {
	/** Just under 5 blocks tall, as the game rounds its height up to whole blocks when it looks for a way. */
	STANDING(1.2, 4.9, 4.5),
	/** Narrow enough for a doorway whose door stands open, which takes 3 pixels of it. */
	STOOPED(0.7, 1.9, 1.6),
	CRAWLING(0.7, 0.9, 0.6);

	/** A screecher that enters no gap lower than this, in blocks, never stoops. */
	public static final int STANDING_GAP = 5;
	/** How much lower it is than the gap that it fits through. */
	private static final double SLACK = 0.1;

	private final double width;
	private final double height;
	private final double eyeHeight;

	ScreecherPosture(double width, double height, double eyeHeight) {
		this.width = width;
		this.height = height;
		this.eyeHeight = eyeHeight;
	}

	public double width() {
		return width;
	}

	public double height() {
		return height;
	}

	public double eyeHeight() {
		return eyeHeight;
	}

	/** Whether it has to bend for this one, and is slower. */
	public boolean isLow() {
		return this != STANDING;
	}

	/** The height that must be free for it to take this posture, if it enters no gap lower than this. */
	public double roomNeeded(int lowestGap) {
		if (!isLow()) {
			return height;
		}
		return lowestGap >= STANDING_GAP ? Double.POSITIVE_INFINITY : Math.max(height, lowestGap - SLACK);
	}

	/** The tallest posture that fits under a ceiling this high, if it enters no gap lower than the lowest. */
	public static Optional<ScreecherPosture> tallest(double room, int lowestGap) {
		for (ScreecherPosture posture : values()) {
			if (room >= posture.roomNeeded(lowestGap)) {
				return Optional.of(posture);
			}
		}
		return Optional.empty();
	}

	/** The one with this ordinal. */
	public static ScreecherPosture byId(int id) {
		return id >= 0 && id < values().length ? values()[id] : STANDING;
	}
}
