package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.geckolib.loading.definition.animation.ActorAnimation;
import io.github.thecrayonlord.eldritchhorror.client.CreatureFiles.Change;
import io.github.thecrayonlord.eldritchhorror.entity.TentaclePlace;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.DoubleStream;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** Where a tentacle is drawn, from the crown of the body to what it holds. */
class TentacleShapeTest {
	private static final double UNITS_PER_BLOCK = 16;
	private static final double TICK = 0.05;
	/** Where it stands for a boat, in the surface. The boat is to the south of it. */
	private static final Vec3 STANDS = new Vec3(3, 62, -4);
	private static final double[] DEPTHS = {4, 8, 14, 30, 48};
	/** The half width and the least height of what can be struck, and how far outside that a blow still counts. */
	private static final double HALF = 0.9;
	private static final double LEAST_HEIGHT = 3;
	private static final double PICK_RADIUS = 0.5;
	/** What is as near as this to the middle of a swimmer lies on them, and cannot be struck. */
	private static final double ON_THEM = 0.8;
	/** So much longer than it is made a part of it may be for a moment, right below the surface or deeper. */
	private static final double DRAWN_OUT = 1.5;
	private static final double DRAWN_OUT_DEEPER = 1.15;

	private final Map<String, ActorAnimation> animations = CreatureFiles.animations("kraken_tentacle");
	private final double[] joints = DoubleStream.concat(Arrays.stream(CreatureFiles.geometry("kraken_tentacle").bones())
			.filter(bone -> bone.name().startsWith("segment_")).mapToDouble(bone -> bone.pivot().y), DoubleStream.of(0)).toArray();

	TentacleShapeTest() {
		joints[joints.length - 1] = joints[joints.length - 2] + KrakenTentacleRenderer.TIP;
	}

	/* For a boat */

	/** Nobody under water is to see it begin anywhere but at the crown, nor a gap in it, nor any of it below that. */
	@Test
	void growsFromTheCrownWhateverItDoes() {
		for (double deep : DEPTHS) {
			animations.forEach((name, animation) -> {
				for (double time = 0; time <= animation.animLength(); time += TICK) {
					Vec3 rim = rimUnderBoat(deep);
					TentacleShape shape = boat(animation, time, rim);
					String moment = name + " after " + time + ", " + deep + " deep,";
					assertEquals(0, shape.places()[0].distanceTo(rim), 1e-6, moment + " begins elsewhere");
					double stretched = Math.max(1, deep * UNITS_PER_BLOCK / (joints[8] - joints[0]));
					for (int i = 0; i < joints.length; i++) {
						assertTrue(shape.places()[i].y >= rim.y - 1e-6, moment + " goes below the crown");
						if (i > 0) {
							double length = shape.places()[i].distanceTo(shape.places()[i - 1]) * UNITS_PER_BLOCK;
							assertTrue(length <= (joints[i] - joints[i - 1]) * stretched * (deep < 8 ? DRAWN_OUT : DRAWN_OUT_DEEPER),
									moment + " joint " + i + " is " + length + " long");
						}
					}
				}
			});
		}
	}

	/** So that it comes out of the crown as it rises, and goes back into it, and is not there in the water at once. */
	@Test
	void beginsAndEndsInTheCrown() {
		for (double deep : DEPTHS) {
			Vec3 rim = rimUnderBoat(deep);
			for (TentacleShape shape : new TentacleShape[] {boat(animations.get("rise"), 0, rim),
					boat(animations.get("sink"), animations.get("sink").animLength(), rim),
					boat(animations.get("cut"), animations.get("cut").animLength(), rim)}) {
				for (Vec3 place : shape.places()) {
					assertTrue(place.distanceTo(rim) < 0.8, "it is still " + place.subtract(rim) + " from the crown, " + deep + " deep");
				}
			}
		}
	}

	/** What stands out of the water is as the animations have it, as the hitbox is made for that. */
	@Test
	void changesNothingAboveTheWater() {
		for (String name : new String[] {"sway", "grip"}) {
			TentacleShape shape = boat(animations.get(name), 1, rimUnderBoat(14));
			double[] lean = turns(animations.get(name), 1);
			double along = 0;
			double up = (joints[0] + lift(animations.get(name), 1)) / UNITS_PER_BLOCK;
			double leans = 0;
			for (int i = 0; i < lean.length; i++) {
				if (up > 0) {
					assertEquals(0, shape.places()[i].distanceTo(STANDS.add(0, up, along)), 0.25, name + " joint " + i);
				}
				leans += lean[i];
				along += (joints[i + 1] - joints[i]) * Math.sin(Math.toRadians(leans)) / UNITS_PER_BLOCK;
				up += (joints[i + 1] - joints[i]) * Math.cos(Math.toRadians(leans)) / UNITS_PER_BLOCK;
			}
		}
	}

	private static Vec3 rimUnderBoat(double deep) {
		Vec3 crown = STANDS.add(0, -deep, 4);
		return TentaclePlace.rim(crown, Math.atan2(-4, 0));
	}

	private double[] turns(ActorAnimation animation, double time) {
		Map<String, Change> pose = CreatureFiles.pose(animation, time);
		double[] turns = new double[joints.length - 1];
		Arrays.setAll(turns, i -> pose.getOrDefault("segment_" + (i + 1), Change.NONE).turn().x);
		return turns;
	}

	private static double lift(ActorAnimation animation, double time) {
		return CreatureFiles.pose(animation, time).get("arm").move().y;
	}

	private TentacleShape boat(ActorAnimation animation, double time, Vec3 rim) {
		Quaterniond[] turns = Arrays.stream(turns(animation, time)).mapToObj(turn -> new Quaterniond().rotateX(-Math.toRadians(turn)))
				.toArray(Quaterniond[]::new);
		return TentacleShape.forBoat(turns, joints, lift(animation, time), rim, STANDS, 0);
	}

	/* For a swimmer */

	private static final Vec3 BEAK = new Vec3(0, 48, 0);
	private static final Vec3 RIM = TentaclePlace.rim(BEAK, 0.7);
	/** Where their feet may be, from the surface to the beak, and for a diver below that. */
	private static final double[] FEET = {12.4, 9, 5, 2, 0.3, -2.1, -4, -8};

	private TentacleShape swimmer(Vec3 feet, double grown, double seconds) {
		return TentacleShape.forSwimmer(joints, RIM, feet, grown, 0, seconds);
	}

	@Test
	void reachesFromTheCrownToTheSwimmerAndRoundThem() {
		for (double up : FEET) {
			Vec3 feet = BEAK.add(0, up, 0);
			TentacleShape shape = swimmer(feet, 1, 3);
			assertEquals(0, shape.places()[0].distanceTo(RIM), 1e-6);
			Vec3 waist = feet.add(0, TentaclePlace.WAIST, 0);
			for (int i = joints.length - 4; i < joints.length; i++) {
				double off = shape.places()[i].distanceTo(waist);
				assertTrue(off > 0.35 && off < 0.7, "its end is " + off + " from the waist of one " + up + " above the beak");
			}
		}
	}

	/** Whoever aims at what they see must hit it, all the way from the crown to where it bends over. */
	@Test
	void isSeenWhereItCanBeStruck() {
		double farthest = 0;
		double highest = 0;
		for (double up : FEET) {
			Vec3 feet = BEAK.add(0, up, 0);
			Vec3 beside = TentaclePlace.beside(feet, RIM);
			double reached = up + TentaclePlace.WAIST;
			double height = Math.max(LEAST_HEIGHT, Math.abs(reached));
			for (double seconds = 0; seconds < 4; seconds += 0.1) {
				Vec3[] places = swimmer(feet, 1, seconds).places();
				Vec3 waist = feet.add(0, TentaclePlace.WAIST, 0);
				for (int i = 0; i < places.length; i++) {
					if (places[i].distanceTo(waist) < ON_THEM) {
						continue;
					}
					double off = places[i].subtract(beside).horizontalDistance();
					farthest = Math.max(farthest, off);
					double out = (places[i].y - BEAK.y) * (reached < 0 ? -1 : 1);
					highest = Math.max(highest, out - height);
				}
			}
		}
		assertTrue(farthest < HALF + PICK_RADIUS, "its middle is up to " + farthest + " from that of its hitbox");
		assertTrue(highest < PICK_RADIUS, "it goes " + highest + " beyond its hitbox");
	}

	/** It is drawn in as they are dragged, and does not grow thinner or shorter for that. */
	@Test
	void isDrawnInAtTheCrownAsTheyComeNearer() {
		double before = Double.MAX_VALUE;
		for (double up : new double[] {12.4, 9, 5, 2, 0.3}) {
			Vec3[] places = swimmer(BEAK.add(0, up, 0), 1, 0).places();
			double length = 0;
			for (int i = 1; i < places.length; i++) {
				double segment = places[i].distanceTo(places[i - 1]) * UNITS_PER_BLOCK;
				assertTrue(segment <= joints[i] - joints[i - 1] + 1e-6, "a segment is drawn out to " + segment);
				length += segment;
			}
			assertTrue(length < before - 1, "it is " + length + " long at " + up);
			before = length;
		}
	}

	@Test
	void comesOutOfTheCrownBitByBit() {
		Vec3 feet = BEAK.add(0, 12.4, 0);
		for (Vec3 place : swimmer(feet, 0, 1).places()) {
			assertEquals(0, place.distanceTo(RIM), 1e-6);
		}
		double before = RIM.y;
		for (double grown = 0.1; grown < 0.8; grown += 0.1) {
			double tip = swimmer(feet, grown, 1).places()[joints.length - 1].y;
			assertTrue(tip > before, "its tip should come nearer");
			before = tip;
		}
	}

	/** From a boat to one who jumped out of it: nothing of it leaps, and it does not swing the long way round. */
	@Test
	void comesOverFromTheBoatWithoutALeap() {
		Vec3 crown = STANDS.add(0, -14, 4);
		Vec3 rim = TentaclePlace.rim(crown, Math.atan2(-4, 0));
		TentacleShape boat = boat(animations.get("grip"), 0, rim);
		TentacleShape swimmer = TentacleShape.forSwimmer(joints, rim, STANDS.add(1.5, -1.4, 3), 1, 0, 0);
		TentacleShape before = boat;
		for (int tick = 1; tick <= 8; tick++) {
			TentacleShape now = TentacleShape.between(boat, swimmer, tick / 8.0);
			for (int i = 0; i < joints.length; i++) {
				double moved = now.places()[i].distanceTo(before.places()[i]);
				double all = swimmer.places()[i].distanceTo(boat.places()[i]);
				assertTrue(moved <= 0.2 * all + 1e-9, "joint " + i + " moved " + moved + " of " + all + " in a tick");
			}
			before = now;
		}
		assertEquals(swimmer, before);
	}

	/* The bones */

	@Test
	void theBonesPutItThere() {
		Vec3 drawnAt = new Vec3(1, 50, -2);
		for (TentacleShape shape : new TentacleShape[] {boat(animations.get("grip"), 1, rimUnderBoat(14)),
				boat(animations.get("rise"), 0.4, rimUnderBoat(14)), swimmer(BEAK.add(0.5, 7, 0.2), 1, 1),
				swimmer(BEAK.add(0, -4, 0), 1, 1), swimmer(BEAK.add(0, 0.3, 0), 1, 2)}) {
			TentacleShape.Bone[] bones = shape.bones(joints, drawnAt);
			Quaterniond turned = new Quaterniond();
			Vector3d at = new Vector3d();
			double stood = 0;
			for (int i = 0; i < bones.length; i++) {
				at.add(turned.transform(new Vector3d(bones[i].move()).add(0, joints[i] - stood, 0)));
				turned.mul(bones[i].turn());
				stood = joints[i];
				Vec3 foot = drawnAt.add(at.x / UNITS_PER_BLOCK, at.y / UNITS_PER_BLOCK, at.z / UNITS_PER_BLOCK);
				assertEquals(0, foot.distanceTo(shape.places()[i]), 1e-6, "joint " + i);
				Vector3d end = turned.transform(new Vector3d(0, (joints[i + 1] - joints[i]) * bones[i].length(), 0)).add(at);
				assertEquals(0, drawnAt.add(end.x / UNITS_PER_BLOCK, end.y / UNITS_PER_BLOCK, end.z / UNITS_PER_BLOCK)
						.distanceTo(shape.places()[i + 1]), 1e-6, "the end of segment " + i);
			}
		}
	}

	/** Its suckers are on the side that it holds with. */
	@Test
	void turnsItsSuckersToWhatItHolds() {
		Vec3 feet = BEAK.add(0, 9, 0);
		TentacleShape shape = swimmer(feet, 1, 0);
		TentacleShape.Bone[] bones = shape.bones(joints, BEAK);
		Quaterniond turned = new Quaterniond();
		for (int i = 0; i < bones.length; i++) {
			turned.mul(bones[i].turn());
			Vector3d front = turned.transform(new Vector3d(0, 0, -1));
			Vec3 to = feet.add(0, TentaclePlace.WAIST, 0).subtract(shape.places()[i]).normalize();
			boolean upright = shape.places()[i].y > BEAK.y + 1 && shape.places()[i].y < feet.y - 1;
			if (upright || i >= bones.length - 3) {
				double level = front.x * to.x + front.z * to.z;
				assertTrue(level > 0.05, "segment " + i + " is turned away: " + level);
			}
		}
	}
}
