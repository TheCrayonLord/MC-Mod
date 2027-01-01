package io.github.thecrayonlord.eldritchhorror.client;

import io.github.thecrayonlord.eldritchhorror.net.SwimmerHoldPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/**
 * Where the kraken takes this client's player, as the server last told it. The server sees to it that a client that
 * ignores this gains nothing.
 */
public final class SwimmerHold {
	private static SwimmerHoldPayload current = SwimmerHoldPayload.FREE;

	private SwimmerHold() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(SwimmerHoldPayload.TYPE, (payload, context) -> current = payload);
		ClientPlayConnectionEvents.DISCONNECT.register((connection, client) -> current = SwimmerHoldPayload.FREE);
	}

	/** Moves the player as the kraken does, in place of their own swimming. False if it does not hold them. */
	public static boolean move(LocalPlayer player) {
		if (!current.holds() || !player.isAlive() || player.isPassenger()) {
			return false;
		}
		player.move(MoverType.SELF, current.step(player.position()));
		player.setDeltaMovement(Vec3.ZERO);
		return true;
	}
}
