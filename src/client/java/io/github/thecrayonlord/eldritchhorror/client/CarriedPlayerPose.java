package io.github.thecrayonlord.eldritchhorror.client;

import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;

/**
 * How a player is drawn whom a night-gaunt carries: hanging with straight legs, and with the shoulders in its hands
 * whatever way the player looks. Only the drawing changes, not where they look or how they are turned.
 */
public final class CarriedPlayerPose {
	/** As far as the game turns the head of a rider from the body, in degrees: 85, of which the body follows a fifth. */
	private static final float MOST_HEAD_TURN = 68;

	private CarriedPlayerPose() {
	}

	/**
	 * @param heading the way the night-gaunt's body is turned
	 * @param headRot the way the player's head is turned
	 */
	public static void apply(AvatarRenderState player, float heading, float headRot) {
		float headTurn = Math.clamp(Mth.wrapDegrees(headRot - heading), -MOST_HEAD_TURN, MOST_HEAD_TURN);
		player.bodyRot = heading;
		player.yRot = player.isUpsideDown ? -headTurn : headTurn;
		// This alone is what makes the game draw them sitting.
		player.isPassenger = false;
		// One who sneaks would also be drawn lower, out of the hands.
		player.isCrouching = false;
	}
}
