package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class HeadTurnTest {
	private static final Quaternionf BODY = rotation(new Vector3f(-0.6F, 0.1F, 0.05F));
	private static final Vector3f NECK = new Vector3f(-0.9F, -0.2F, 0.3F);
	private static final Vector3f HEAD = new Vector3f(0.8F, 0.1F, -0.4F);
	private static final Vector3f AHEAD = new Vector3f(0, 0, -1);

	private static Quaternionf rotation(Vector3f turn) {
		return HeadTurn.rotation(turn, new Quaternionf());
	}

	private static HeadTurn turn(double yaw, double pitch) {
		HeadTurn turn = new HeadTurn();
		// One that it has done before must leave nothing behind.
		turn.start(rotation(HEAD), 20, -30);
		turn.bend(new Vector3f(NECK), 0.3, 0.6);
		turn.start(BODY, yaw, pitch);
		return turn;
	}

	/** Which way the head points, as a model is seen: north is ahead and east to its right. */
	private static Vector3f look(HeadTurn turn, double neckShare) {
		Vector3f neck = new Vector3f(NECK);
		turn.bend(neck, neckShare, neckShare);
		Vector3f head = new Vector3f(HEAD);
		turn.bend(head, 1 - neckShare, 1 - neckShare);
		return new Quaternionf(BODY).mul(rotation(neck)).mul(rotation(head)).transform(new Vector3f(AHEAD));
	}

	private static void assertSame(Vector3f expected, Vector3f actual) {
		assertEquals(0, expected.distance(actual), 1e-4, expected + " and " + actual);
	}

	@Test
	void changesNothingWhenItLooksAhead() {
		Vector3f neck = new Vector3f(NECK);
		turn(0, 0).bend(neck, 1, 1);
		assertSame(new Vector3f(0), rotation(neck).difference(rotation(NECK))
				.getEulerAnglesZYX(new Vector3f()));
	}

	/** However the joints before it are turned, the head comes round by the whole angle over the ground. */
	@Test
	void turnsTheWholeHeadByTheAngleAskedFor() {
		Vector3f ahead = look(turn(0, 0), 0.4);
		assertSame(new Vector3f(ahead).rotateY((float) Math.toRadians(-70)), look(turn(70, 0), 0.4));
		Vector3f down = look(turn(0, 30), 0.4);
		assertSame(new Vector3f(ahead).rotateX((float) Math.toRadians(-30)), down);
		assertSame(new Vector3f(down).rotateY((float) Math.toRadians(40)), look(turn(-40, 30), 0.4));
	}
}
