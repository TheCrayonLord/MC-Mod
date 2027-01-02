package io.github.thecrayonlord.eldritchhorror.entity;

import io.github.thecrayonlord.eldritchhorror.core.Approach;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherBody;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherGait;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * How a screecher is seen to move and to hold its head. The server and each client work it out for themselves from what both
 * know, so that it is drawn as it can be hit.
 */
public final class ScreecherMotion {
	private static final int TICKS_PER_SECOND = 20;
	/** How much of a change in its speed shows within a tick. Clients see it move in uneven steps. */
	private static final double SPEED_SHARE = 0.4;
	/** How fast its head can come round, in degrees a tick, as when it bends low and has less room. */
	private static final float HEAD_TURN = 15;

	private final ScreecherEntity screecher;
	private ScreecherGait gait = ScreecherGait.IDLE;
	private double speed;
	private float yaw;
	private float oldYaw;
	private float pitch;
	private float oldPitch;

	ScreecherMotion(ScreecherEntity screecher) {
		this.screecher = screecher;
	}

	/** To be called once it has moved. */
	void tick() {
		Vec3 moved = new Vec3(screecher.getX() - screecher.xo, screecher.getY() - screecher.yo,
				screecher.getZ() - screecher.zo);
		double now = (screecher.isClimbing() ? moved.length() : moved.horizontalDistance()) * TICKS_PER_SECOND;
		speed = Mth.lerp(SPEED_SHARE, speed, now);
		gait = ScreecherGait.of(screecher.posture(), screecher.isClimbing(), screecher.isLeaving(), speed);
		oldYaw = yaw;
		oldPitch = pitch;
		double wanted = gait.yaw(Mth.wrapDegrees(screecher.getYHeadRot() - screecher.yBodyRot));
		yaw = Approach.value(yaw, (float) wanted, HEAD_TURN);
		pitch = Approach.value(pitch, (float) gait.pitch(screecher.getXRot()), HEAD_TURN);
	}

	public ScreecherGait gait() {
		return gait;
	}

	/** How many times as fast as it is made its animation is to run. */
	public double rate() {
		return gait.rate(speed);
	}

	/** How far its head is turned to the right of its body, in degrees. */
	public float headYaw(float partialTick) {
		return Mth.lerp(partialTick, oldYaw, yaw);
	}

	/** How far its head is bent down, in degrees. */
	public float headPitch(float partialTick) {
		return Mth.lerp(partialTick, oldPitch, pitch);
	}

	/** Gives the box of this part as it is now. Unlike {@link #parts} it makes nothing, as it is asked for every tick. */
	void place(int part, ScreecherBody.Target target) {
		ScreecherBody.place(gait, part, screecher.getX(), screecher.getY(), screecher.getZ(), screecher.yBodyRot,
				screecher.yBodyRot + yaw, target);
	}

	/** Where its head and claws are now, in the order that {@link ScreecherBody} gives them. */
	public List<ScreecherBody.Box> parts() {
		return ScreecherBody.parts(gait, screecher.getX(), screecher.getY(), screecher.getZ(), screecher.yBodyRot,
				screecher.yBodyRot + yaw);
	}
}
