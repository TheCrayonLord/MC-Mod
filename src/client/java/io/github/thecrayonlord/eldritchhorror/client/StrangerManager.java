package io.github.thecrayonlord.eldritchhorror.client;

import io.github.thecrayonlord.eldritchhorror.core.StrangerForm;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.StrangerEntity;
import io.github.thecrayonlord.eldritchhorror.net.StrangerPayload;
import io.github.thecrayonlord.eldritchhorror.net.StrangerView;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * Shows this client's player the stranger that the server tells it of. {@link StrangerView} says how the
 * sighting goes, and this does the same to an entity in this client's world only.
 */
public final class StrangerManager {
	/** Next to the phantom's. No entity of the server's has this id, as those count up from 1. */
	private static final int STRANGER_ID = Integer.MIN_VALUE + 1;

	private static final StrangerView VIEW = new StrangerView();
	/** There whenever the view shows something. */
	private static @Nullable StrangerEntity stranger;

	private StrangerManager() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(StrangerPayload.TYPE,
				(payload, context) -> receive(context.client().level, payload));
		ClientTickEvents.END_LEVEL_TICK.register(StrangerManager::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((connection, client) -> forget());
	}

	private static void receive(ClientLevel level, StrangerPayload payload) {
		switch (VIEW.accept(payload)) {
			case APPEARED -> {
				stranger = create(level, payload);
				// This also removes one that is still there, as it has the same id.
				level.addEntity(stranger);
			}
			case SLIPPING -> stranger.slip(VIEW.slipsToItsRight());
			case GONE -> {
				level.removeEntity(STRANGER_ID, Entity.RemovalReason.DISCARDED);
				stranger = null;
			}
			case NONE -> {
			}
		}
	}

	private static StrangerEntity create(ClientLevel level, StrangerPayload payload) {
		StrangerEntity entity = new StrangerEntity(ModEntities.STRANGER, level);
		entity.setId(STRANGER_ID);
		entity.setForm(StrangerForm.values()[payload.form()]);
		entity.snapTo(payload.peek(), payload.yaw(), 0);
		return entity;
	}

	private static void tick(ClientLevel level) {
		if (stranger == null) {
			return;
		}
		if (stranger.isRemoved() || stranger.level() != level) {
			forget();
		} else {
			stranger.setPos(VIEW.tick());
		}
	}

	/** Its world is gone, and it with that. */
	private static void forget() {
		VIEW.forget();
		stranger = null;
	}
}
