package io.github.thecrayonlord.eldritchhorror.client;

import io.github.thecrayonlord.eldritchhorror.net.BoatHoldPayload;
import java.util.function.IntPredicate;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/**
 * How much the boat of this client's player is slowed, as the server last told it. The server sees to it that a
 * client that ignores this gains nothing.
 */
public final class BoatHold {
	private static final BoatHold CURRENT = new BoatHold();

	private int boatId;
	private float factor = 1;

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(BoatHoldPayload.TYPE, (payload, context) -> CURRENT.accept(payload));
		ClientTickEvents.END_LEVEL_TICK.register(level -> CURRENT.tick(id -> level.getEntity(id) != null));
		ClientPlayConnectionEvents.DISCONNECT.register((connection, client) -> CURRENT.forget());
	}

	/** The share of its speed that this boat keeps. */
	public static float factorFor(int boatId) {
		return CURRENT.factor(boatId);
	}

	public void accept(BoatHoldPayload payload) {
		if (payload.factor() < 1) {
			boatId = payload.boatId();
			factor = payload.factor();
		} else if (payload.boatId() == boatId) {
			forget();
		}
	}

	public void tick(IntPredicate exists) {
		if (!exists.test(boatId)) {
			forget();
		}
	}

	public void forget() {
		factor = 1;
	}

	public float factor(int boatId) {
		return boatId == this.boatId ? factor : 1;
	}
}
