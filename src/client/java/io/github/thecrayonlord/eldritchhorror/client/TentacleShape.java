package io.github.thecrayonlord.eldritchhorror.client;

import io.github.thecrayonlord.eldritchhorror.entity.TentaclePlace;
import java.util.Arrays;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Where a tentacle is, from the crown of the body to its tip: the place of the foot of each segment and, last, of its
 * tip, and which way the side with the suckers is turned. It can be worked out for a boat and for a swimmer, and for
 * what lies between, as one is lent from the one to the other.
 *
 * <p>It is as long as it has to be: what is not needed of it is drawn in at the crown, so that it grows out of that and
 * goes back into it. It is only drawn out longer than it is made if the way is longer than all of it.
 *
 * @param places in blocks, one more than there are segments
 * @param fronts for each segment
 */
record TentacleShape(Vec3[] places, Vec3[] fronts) {
	private static final double UNITS_PER_BLOCK = 16;
	private static final Vec3 UP = new Vec3(0, 1, 0);

	/** How low the animations move it when it is to be gone, and when it is up, in model units. */
	static final double GONE = -150;
	static final double IS_UP = -13;
	/** How far below the surface its tip is then, in model units. */
	static final double TIP_WHEN_GONE = 11;
	/** So much of the way down from the surface, as a share, it keeps straight, before it leans in to the crown. */
	private static final double STRAIGHT = 0.08;

	/** How far from the middle of a swimmer it winds itself round them, in blocks, and how far round, in radians. */
	private static final double COIL = 0.52;
	private static final double ROUND = Math.toRadians(300);
	/** How far it comes down on the way round them. */
	private static final double COIL_DROPS = 0.45;
	/** How far short of a swimmer's height it begins to bend over to them. */
	private static final double BENDS = 0.9;
	/** The least that it rises from the crown, which it needs to bend over to one who is at the beak. */
	private static final double LEAST_RISE = 1.7;
	/** How far it swings from side to side when it holds someone, and when it is cut. */
	private static final double SWAYS = 0.22;
	private static final double THRASHES = 0.8;
	private static final int POINTS = 40;

	/** A bone: how it is turned from the one before it, how far it is moved first, and how long its segment is. */
	record Bone(Quaterniond turn, Vector3d move, double length) {
	}

	/**
	 * For a boat.
	 *
	 * @param turns how each segment is turned from the one before it, by its animation and by its reach for the boat
	 * @param joints how high the foot of each segment is at rest in model units and, last, the tip
	 * @param lift how much higher the whole is than at rest, in model units
	 * @param rim where on the crown it grows
	 * @param stands where it stands in the surface
	 * @param yaw which way it is turned there, in degrees
	 */
	static TentacleShape forBoat(Quaterniond[] turns, double[] joints, double lift, Vec3 rim, Vec3 stands, double yaw) {
		int count = turns.length;
		int first = TentacleReach.FIRST_BENT;
		double deep = Math.max(stands.y - rim.y, 1.0E-3);
		// The animations move it as far as it takes in shallow water. The crown may be deeper than that.
		double gone = Math.clamp((IS_UP - lift) / (IS_UP - GONE), 0, 1);
		double lower = gone * Math.max(0, deep * UNITS_PER_BLOCK - TIP_WHEN_GONE);
		Vec3[] places = new Vec3[count + 1];
		Vec3[] fronts = new Vec3[count];
		Quaterniond turned = new Quaterniond().rotateY(Math.toRadians(180 - yaw));
		Vector3d at = new Vector3d(0, joints[0] + lift - lower, 0);
		for (int i = 0; i <= count; i++) {
			if (i >= first) {
				places[i] = drawnIn(stands.add(at.x / UNITS_PER_BLOCK, at.y / UNITS_PER_BLOCK, at.z / UNITS_PER_BLOCK), rim,
						stands, deep);
			}
			if (i < count) {
				turned.mul(turns[i]);
				at.add(turned.transform(new Vector3d(0, joints[i + 1] - joints[i], 0)));
				fronts[i] = vec(turned.transform(new Vector3d(0, 0, -1)));
			}
		}
		Vec3 top = places[first];
		Vec3 aside = top.subtract(guide(top.y, rim, stands, deep)).multiply(1, 0, 1);
		Vec3[] root = new Vec3[POINTS + 1];
		for (int i = 0; i <= POINTS; i++) {
			double share = (double) i / POINTS;
			root[i] = guide(Mth.lerp(share, rim.y, top.y), rim, stands, deep).add(aside.scale(share * share));
		}
		Way way = new Way(root);
		double stretch = Math.max(1, way.length() * UNITS_PER_BLOCK / (joints[first] - joints[0]));
		for (int i = 0; i < first; i++) {
			places[i] = way.at(way.length() - (joints[first] - joints[i]) / UNITS_PER_BLOCK * stretch);
		}
		return new TentacleShape(places, fronts);
	}

	/** What is under water of it leans in to the crown, the more the deeper it is, and nothing is below that. */
	private static Vec3 drawnIn(Vec3 place, Vec3 rim, Vec3 stands, double deep) {
		double share = leansIn(place.y, stands, deep);
		Vec3 guide = guide(place.y, rim, stands, deep);
		return new Vec3(guide.x + (place.x - stands.x) * (1 - share), Math.max(place.y, rim.y),
				guide.z + (place.z - stands.z) * (1 - share));
	}

	private static Vec3 guide(double height, Vec3 rim, Vec3 stands, double deep) {
		double share = leansIn(height, stands, deep);
		return new Vec3(Mth.lerp(share, stands.x, rim.x), height, Mth.lerp(share, stands.z, rim.z));
	}

	private static double leansIn(double height, Vec3 stands, double deep) {
		return smooth(((stands.y - height) / deep - STRAIGHT) / (1 - STRAIGHT));
	}

	/**
	 * For a swimmer, above the crown or below it. It goes up beside them, where it can be struck, and over to them, and
	 * winds itself round them.
	 *
	 * @param grown how much of that way it has come, from 0 to 1
	 * @param pain how much it thrashes, from 0 to 1
	 * @param seconds time, for it to sway by
	 */
	static TentacleShape forSwimmer(double[] joints, Vec3 rim, Vec3 feet, double grown, double pain, double seconds) {
		Way way = wayTo(rim, feet, pain, seconds);
		int count = joints.length - 1;
		double all = joints[count] - joints[0];
		double stretch = Math.max(1, way.length() * UNITS_PER_BLOCK / all);
		double tip = Math.clamp(grown, 0, 1) * way.length();
		Vec3[] places = new Vec3[count + 1];
		Vec3[] fronts = new Vec3[count];
		for (int i = 0; i <= count; i++) {
			double along = tip - (joints[count] - joints[i]) / UNITS_PER_BLOCK * stretch;
			places[i] = way.at(along);
			if (i < count) {
				fronts[i] = way.frontAt(along + (joints[i + 1] - joints[i]) / UNITS_PER_BLOCK * stretch / 2);
			}
		}
		return new TentacleShape(places, fronts);
	}

	private static Way wayTo(Vec3 rim, Vec3 feet, double pain, double seconds) {
		Vec3 waist = feet.add(0, TentaclePlace.WAIST, 0);
		Vec3 beside = TentaclePlace.beside(feet, rim);
		double out = waist.y < rim.y ? -1 : 1;
		double rise = Math.max(LEAST_RISE, Math.abs(waist.y - rim.y)) - BENDS;
		Vec3 over = feet.subtract(beside).multiply(1, 0, 1);
		over = over.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : over.normalize();
		Vec3 aside = new Vec3(-over.z, 0, over.x);
		Vec3[] points = new Vec3[3 * POINTS + 1];
		Vec3 bend = new Vec3(beside.x, rim.y + out * rise, beside.z);
		Vec3 end = waist.add(aside.scale(COIL)).add(0, COIL_DROPS / 2, 0);
		for (int i = 0; i <= POINTS; i++) {
			double share = (double) i / POINTS;
			double swing = Math.sin(Math.PI * share) * (SWAYS * (1 - pain) * Math.sin(1.7 * seconds - 5 * share)
					+ THRASHES * pain * Math.sin(15 * seconds - 9 * share));
			points[i] = rim.lerp(bend, share).add(beside.subtract(rim).multiply(1, 0, 1).scale(smooth(share) - share))
					.add(aside.scale(swing));
			Vec3 up = bend.add(0, out * 1.5 * BENDS, 0);
			Vec3 along = end.subtract(over.scale(0.7)).add(0, 0.25 * out, 0);
			points[POINTS + i] = curve(bend, up, along, end, share);
			double turn = share * ROUND;
			points[2 * POINTS + i] = waist.add(aside.scale(COIL * Math.cos(turn))).add(over.scale(COIL * Math.sin(turn)))
					.add(0, COIL_DROPS * (0.5 - share), 0);
		}
		Way way = new Way(points);
		way.carryFront(over, 2 * POINTS, waist);
		return way;
	}

	private static Vec3 curve(Vec3 from, Vec3 first, Vec3 second, Vec3 to, double share) {
		double rest = 1 - share;
		return from.scale(rest * rest * rest).add(first.scale(3 * rest * rest * share)).add(second.scale(3 * rest * share * share))
				.add(to.scale(share * share * share));
	}

	/** So much of the way from one to the other. */
	static TentacleShape between(TentacleShape one, TentacleShape other, double share) {
		if (share <= 0 || share >= 1) {
			return share <= 0 ? one : other;
		}
		double eased = smooth(share);
		Vec3[] places = new Vec3[one.places.length];
		Arrays.setAll(places, i -> one.places[i].lerp(other.places[i], eased));
		Vec3[] fronts = new Vec3[one.fronts.length];
		Arrays.setAll(fronts, i -> one.fronts[i].lerp(other.fronts[i], eased));
		return new TentacleShape(places, fronts);
	}

	/**
	 * How the bones have to be turned and moved for the tentacle to lie like this, if the whole is drawn at a place and not
	 * turned.
	 *
	 * @param joints as for {@link #forBoat}
	 */
	Bone[] bones(double[] joints, Vec3 drawnAt) {
		int count = fronts.length;
		Quaterniond[] turned = new Quaterniond[count];
		Vec3 way = UP;
		// From the tip, so that what is drawn in at the crown lies in line with what comes out of it.
		for (int i = count - 1; i >= 0; i--) {
			Vec3 along = places[i + 1].subtract(places[i]);
			way = along.lengthSqr() > 1.0E-8 ? along.normalize() : way;
			turned[i] = facing(way, fronts[i]);
		}
		Bone[] bones = new Bone[count];
		Quaterniond before = new Quaterniond();
		Vec3 from = drawnAt;
		double stood = 0;
		for (int i = 0; i < count; i++) {
			Vector3d move = joml(places[i].subtract(from)).mul(UNITS_PER_BLOCK);
			before.transformInverse(move).sub(0, joints[i] - stood, 0);
			Quaterniond turn = new Quaterniond(before).conjugate().mul(turned[i]);
			double length = places[i + 1].distanceTo(places[i]) * UNITS_PER_BLOCK / (joints[i + 1] - joints[i]);
			bones[i] = new Bone(turn, move, length);
			before = turned[i];
			from = places[i];
			stood = joints[i];
		}
		return bones;
	}

	/** Turned so that it points this way, with its front as near to this as can be. */
	private static Quaterniond facing(Vec3 way, Vec3 front) {
		Vec3 back = front.subtract(way.scale(front.dot(way))).scale(-1);
		if (back.lengthSqr() < 1.0E-6) {
			back = way.cross(Math.abs(way.x) < 0.7 ? new Vec3(1, 0, 0) : UP);
		}
		back = back.normalize();
		Vec3 left = way.cross(back);
		return new Quaterniond().setFromNormalized(new Matrix3d(joml(left), joml(way), joml(back)));
	}

	private static double smooth(double share) {
		double in = Math.clamp(share, 0, 1);
		return in * in * (3 - 2 * in);
	}

	private static Vector3d joml(Vec3 vector) {
		return new Vector3d(vector.x, vector.y, vector.z);
	}

	private static Vec3 vec(Vector3d vector) {
		return new Vec3(vector.x, vector.y, vector.z);
	}

	/** A line through points, to go along. */
	private static final class Way {
		private final Vec3[] points;
		private final double[] lengths;
		private final Vec3[] fronts;

		Way(Vec3[] points) {
			this.points = points;
			this.lengths = new double[points.length];
			this.fronts = new Vec3[points.length];
			for (int i = 1; i < points.length; i++) {
				lengths[i] = lengths[i - 1] + points[i].distanceTo(points[i - 1]);
			}
		}

		double length() {
			return lengths[lengths.length - 1];
		}

		/** The place so far along it. What is before its beginning is there, and the same at its end. */
		Vec3 at(double length) {
			return along(points, length);
		}

		Vec3 frontAt(double length) {
			return along(fronts, length);
		}

		private Vec3 along(Vec3[] values, double length) {
			if (length <= 0) {
				return values[0];
			}
			int next = Arrays.binarySearch(lengths, length);
			next = next < 0 ? -next - 1 : next;
			if (next >= lengths.length) {
				return values[values.length - 1];
			}
			double step = lengths[next] - lengths[next - 1];
			return values[next - 1].lerp(values[next], step < 1.0E-9 ? 1 : (length - lengths[next - 1]) / step);
		}

		/** Takes a front along it that turns no more than the way does. From some point on it comes to face a place. */
		void carryFront(Vec3 front, int from, Vec3 middle) {
			for (int i = 0; i < points.length; i++) {
				Vec3 ahead = points[Math.min(i + 1, points.length - 1)].subtract(points[Math.max(i - 1, 0)]);
				if (ahead.lengthSqr() > 1.0E-12) {
					Vec3 way = ahead.normalize();
					Vec3 level = front.subtract(way.scale(front.dot(way)));
					front = level.lengthSqr() > 1.0E-6 ? level.normalize() : front;
				}
				double share = smooth((double) (i - from) / (POINTS / 3.0));
				fronts[i] = front.lerp(middle.subtract(points[i]).normalize(), share);
			}
		}
	}
}
