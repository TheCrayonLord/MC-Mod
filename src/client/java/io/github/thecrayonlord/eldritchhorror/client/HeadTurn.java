package io.github.thecrayonlord.eldritchhorror.client;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Turns a head by joints that an animation has turned already, each of which does a share of it. All of them turn around axes
 * of the body, so that the head looks to the side and not askew, however the neck is bent. Turns of bones are around X, Y and
 * Z in this order, in radians. One is used for turn after turn, as heads are drawn every frame.
 */
final class HeadTurn {
	private float yaw;
	private float pitch;
	/** How the last joint is turned in the model, without and with what this adds. */
	private final Quaternionf plain = new Quaternionf();
	private final Quaternionf turned = new Quaternionf();
	private double yawDone;
	private double pitchDone;

	private final Quaternionf own = new Quaternionf();
	private final Quaternionf wanted = new Quaternionf();

	/** Yaw to the right and pitch down are in degrees, as the game has them. {@code body} is how what holds the neck is turned. */
	void start(Quaternionf body, double yaw, double pitch) {
		this.yaw = (float) Math.toRadians(yaw);
		this.pitch = (float) Math.toRadians(pitch);
		plain.set(body);
		turned.set(body);
		yawDone = 0;
		pitchDone = 0;
	}

	static Quaternionf rotation(Vector3f turn, Quaternionf to) {
		return to.rotationZYX(turn.z, turn.y, turn.x);
	}

	/** Adds its shares of the whole to the turn of the next joint. */
	void bend(Vector3f joint, double yawShare, double pitchShare) {
		yawDone += yawShare;
		pitchDone += pitchShare;
		plain.mul(rotation(joint, own));
		wanted.rotationY((float) (-yaw * yawDone)).rotateX((float) (-pitch * pitchDone)).mul(plain);
		turned.conjugate().mul(wanted).getEulerAnglesZYX(joint);
		turned.set(wanted);
	}
}
