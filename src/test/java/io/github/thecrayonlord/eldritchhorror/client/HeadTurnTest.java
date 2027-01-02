package io.github.thecrayonlord.eldritchhorror.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class HeadTurnTest {
	private static final Quaternionf BODY = HeadTurn.rotation(new Vector3f(-0.6F, 0.1F, 0.05F));
	private static final Vector3f NECK = new Vector3f(-0.9F, -0.2F, 0.3F);
	private static final Vector3f HEAD = new Vector3f(0.8F, 0.1F, -0.4F);
	private static final Vector3f AHEAD = new Vector3f(0, 0, -1);

	/** Which way the head points, as a model is seen: north is ahead and east to its right. */
	private static Vector3f look(HeadTurn turn, double neckShare) {
		Vector3f neck = turn.bend(NECK, neckShare, neckShare);
		Vector3f head = turn.bend(HEAD, 1 - neckShare, 1 - neckShare);
		return new Quaternionf(BODY).mul(HeadTurn.rotation(neck)).mul(HeadTurn.rotation(head)).transform(new Vector3f(AHEAD));
	}

	private static void assertSame(Vector3f expected, Vector3f actual) {
		assertEquals(0, expected.distance(actual), 1e-4, expected + " and " + actual);
	}

	@Test
	void changesNothingWhenItLooksAhead() {
		HeadTurn turn = new HeadTurn(BODY, 0, 0);
		assertSame(new Vector3f(0), HeadTurn.rotation(turn.bend(NECK, 1, 1)).difference(HeadTurn.rotation(NECK))
				.getEulerAnglesZYX(new Vector3f()));
	}

	/** However the joints before it are turned, the head comes round by the whole angle over the ground. */
	@Test
	void turnsTheWholeHeadByTheAngleAskedFor() {
		Vector3f ahead = look(new HeadTurn(BODY, 0, 0), 0.4);
		assertSame(new Vector3f(ahead).rotateY((float) Math.toRadians(-70)), look(new HeadTurn(BODY, 70, 0), 0.4));
		Vector3f down = look(new HeadTurn(BODY, 0, 30), 0.4);
		assertSame(new Vector3f(ahead).rotateX((float) Math.toRadians(-30)), down);
		assertSame(new Vector3f(down).rotateY((float) Math.toRadians(40)), look(new HeadTurn(BODY, -40, 30), 0.4));
	}
}
