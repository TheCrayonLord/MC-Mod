package io.github.thecrayonlord.eldritchhorror.core;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Where the screecher's head and claws are beyond the box that it moves with, so that they can be hit where they are seen.
 * The places are measured in its model, and {@code ScreecherBodyTest} holds them against it. The claws are boxed where they
 * hang or are set down, not where a strike swings them.
 */
public final class ScreecherBody {
	/* The order of the parts. */
	public static final int HEAD = 0;
	public static final int LEFT_CLAW = 1;
	public static final int RIGHT_CLAW = 2;
	public static final int PARTS = 3;

	/** How far to a side it turns its head at most, in degrees. */
	public static final double MAX_HEAD_YAW = 75;
	/** How far up or down it bends its head at most, in degrees. */
	public static final double MAX_HEAD_PITCH = 45;
	/* What each joint does of the whole turn. */
	public static final double NECK_SHARE = 0.3;
	public static final double NECK_UPPER_SHARE = 0.3;
	public static final double HEAD_SHARE = 0.4;

	private static final double HEAD_WIDTH = 0.9;
	private static final double HEAD_HEIGHT = 1;

	private ScreecherBody() {
	}

	/** A box of this size, with the middle of its underside here. */
	public record Box(double x, double y, double z, double width, double height) {
		public boolean holds(double px, double py, double pz) {
			return Math.abs(px - x) <= width / 2 && Math.abs(pz - z) <= width / 2 && py >= y && py <= y + height;
		}
	}

	/** Takes the box of a part: the middle of its underside, and its size. */
	@FunctionalInterface
	public interface Target {
		void box(double x, double y, double z, double width, double height);
	}

	/** A claw, in blocks: how far out to its side, up and ahead its middle is, and how large it is. */
	private record Claw(double out, double up, double ahead, double width, double height) {
		private void place(double x, double y, double z, double yaw, int side, Target target) {
			box(x, y + up, z, yaw, out * side, ahead, width, height, target);
		}
	}

	/** The head, in blocks: how far ahead the three joints that turn it are, and its middle, and how high that is. */
	private record Head(double neck, double neckUpper, double head, double middle, double up) {
		private void place(double x, double y, double z, double bodyYaw, double turn, Target target) {
			double first = turn * NECK_SHARE;
			double second = first + turn * NECK_UPPER_SHARE;
			double right = sin(first) * (neckUpper - neck) + sin(second) * (head - neckUpper) + sin(turn) * (middle - head);
			double ahead = neck + cos(first) * (neckUpper - neck) + cos(second) * (head - neckUpper)
					+ cos(turn) * (middle - head);
			box(x, y + up, z, bodyYaw, right, ahead, HEAD_WIDTH, HEAD_HEIGHT, target);
		}
	}

	private record Layout(Head head, Claw left, Claw right) {
		private Layout(Head head, Claw both) {
			this(head, both, both);
		}
	}

	private static final Map<ScreecherGait, Layout> LAYOUTS = new EnumMap<>(ScreecherGait.class);

	static {
		for (ScreecherGait gait : ScreecherGait.values()) {
			LAYOUTS.put(gait, layout(gait));
		}
	}

	private static Layout layout(ScreecherGait gait) {
		return switch (gait) {
			case IDLE -> new Layout(new Head(0.15, 0.5, 0.69, 0.95, 4.61), new Claw(0.6, 0.72, 0.45, 0.8, 1.2));
			case WALK -> new Layout(new Head(0.33, 0.7, 0.92, 1.2, 4.32), new Claw(0.66, 0.7, 0.82, 1, 1.2));
			case RUN -> new Layout(new Head(0.74, 1.12, 1.35, 1.65, 3.68), new Claw(0.6, 0.78, 1.6, 1.2, 1.4));
			case FLEE -> new Layout(new Head(1.09, 1.48, 1.8, 2.09, 2.56), new Claw(0.75, 0.6, 1.72, 1.2, 1.2));
			case STOOP -> new Layout(new Head(0.31, 0.61, 0.99, 1.28, 1.58),
					new Claw(0.25, 0.3, 0.18, 0.8, 0.6), new Claw(0.25, 0.3, 1.2, 0.8, 0.6));
			case CRAWL -> new Layout(new Head(-0.41, 0, 0.41, 0.68, 0.56),
					new Claw(0.25, 0.25, -0.31, 0.8, 0.5), new Claw(0.25, 0.25, 0.33, 0.8, 0.5));
			case CLIMB -> new Layout(new Head(-0.3, -0.17, -0.17, 0.1, 4.27),
					new Claw(0.8, 3.25, 0.38, 0.8, 1), new Claw(0.8, 4.33, 0.38, 0.8, 1));
		};
	}

	/** The boxes of a screecher that rests in this posture with its feet here. Yaws are in degrees, as the game has them. */
	public static List<Box> parts(ScreecherPosture posture, double x, double y, double z, double bodyYaw, double headYaw) {
		return parts(ScreecherGait.of(posture, false, false, 0), x, y, z, bodyYaw, headYaw);
	}

	/** The boxes of its head, its left claw and its right claw, in this order, while it moves like this. */
	public static List<Box> parts(ScreecherGait gait, double x, double y, double z, double bodyYaw, double headYaw) {
		List<Box> boxes = new ArrayList<>(PARTS);
		for (int part = 0; part < PARTS; part++) {
			place(gait, part, x, y, z, bodyYaw, headYaw, (px, py, pz, width, height) ->
					boxes.add(new Box(px, py, pz, width, height)));
		}
		return List.copyOf(boxes);
	}

	/** Gives the target the box of one part, by its place in that order. */
	public static void place(ScreecherGait gait, int part, double x, double y, double z, double bodyYaw, double headYaw,
			Target target) {
		Layout layout = LAYOUTS.get(gait);
		switch (part) {
			case HEAD -> layout.head.place(x, y, z, bodyYaw, gait.yaw(Math.IEEEremainder(headYaw - bodyYaw, 360)), target);
			case LEFT_CLAW -> layout.left.place(x, y, z, bodyYaw, -1, target);
			case RIGHT_CLAW -> layout.right.place(x, y, z, bodyYaw, 1, target);
			default -> throw new IllegalArgumentException("no part " + part);
		}
	}

	/** One with its middle this far to the right of and ahead of a place, as seen by who faces this way there. */
	private static void box(double x, double middle, double z, double yaw, double right, double ahead, double width,
			double height, Target target) {
		target.box(x - sin(yaw) * ahead - cos(yaw) * right, middle - height / 2,
				z + cos(yaw) * ahead - sin(yaw) * right, width, height);
	}

	private static double sin(double degrees) {
		return Math.sin(Math.toRadians(degrees));
	}

	private static double cos(double degrees) {
		return Math.cos(Math.toRadians(degrees));
	}
}
