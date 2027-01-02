package io.github.thecrayonlord.eldritchhorror.client;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Turns a head by joints that an animation has turned already, each of which does a share of it. All of them turn around axes
 * of the body, so that the head looks to the side and not askew, however the neck is bent. Turns of bones are around X, Y and
 * Z in this order, in radians.
 */
final class HeadTurn {
	private final float yaw;
	private final float pitch;
	/** How the last joint is turned in the model, without and with what this adds. */
	private final Quaternionf plain;
	private final Quaternionf turned;
	private double yawDone;
	private double pitchDone;

	/** Yaw to the right and pitch down are in degrees, as the game has them. {@code body} is how what holds the neck is turned. */
	HeadTurn(Quaternionf body, double yaw, double pitch) {
		this.yaw = (float) Math.toRadians(yaw);
		this.pitch = (float) Math.toRadians(pitch);
		plain = new Quaternionf(body);
		turned = new Quaternionf(body);
	}

	static Quaternionf rotation(Vector3f turn) {
		return new Quaternionf().rotationZYX(turn.z, turn.y, turn.x);
	}

	/** The turn of the next joint, which has this one now, with its shares of the whole added. */
	Vector3f bend(Vector3f joint, double yawShare, double pitchShare) {
		yawDone += yawShare;
		pitchDone += pitchShare;
		plain.mul(rotation(joint));
		Quaternionf wanted = new Quaternionf().rotationY((float) (-yaw * yawDone)).rotateX((float) (-pitch * pitchDone))
				.mul(plain);
		Vector3f bent = new Quaternionf(turned).conjugate().mul(wanted).getEulerAnglesZYX(new Vector3f());
		turned.set(wanted);
		return bent;
	}
}
