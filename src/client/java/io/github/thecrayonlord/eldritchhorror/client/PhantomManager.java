package io.github.thecrayonlord.eldritchhorror.client;

import io.github.thecrayonlord.eldritchhorror.core.Approach;
import io.github.thecrayonlord.eldritchhorror.core.PhantomRules;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherBody;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import io.github.thecrayonlord.eldritchhorror.net.PhantomPayload;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Shows this client's player the phantom that the server tells it to, and takes it away again. The
 * server knows nothing of it from then on, and nothing that happens to it is sent back.
 */
public final class PhantomManager {
	/** No entity of the server's has this id, as those count up from 1. 0 would stand for none at all. */
	private static final int PHANTOM_ID = Integer.MIN_VALUE;

	private static @Nullable Phantom phantom;

	private PhantomManager() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(PhantomPayload.TYPE,
				(payload, context) -> show(context.client().level, payload));
		ClientTickEvents.END_LEVEL_TICK.register(PhantomManager::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((connection, client) -> phantom = null);
		ClientPreAttackCallback.EVENT.register((client, player, clicks) -> {
			if (clicks > 0 && phantom != null && phantom.isAimedAtBy(player, ClipContext.Block.OUTLINE)) {
				phantom.hit = true;
			}
			// The swing goes on as it would if nothing were there.
			return false;
		});
	}

	private static void show(ClientLevel level, PhantomPayload payload) {
		phantom = new Phantom(level, payload);
		// This also removes one that is still there, as it has the same id.
		level.addEntity(phantom);
	}

	private static void tick(ClientLevel level) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (phantom == null || player == null) {
			return;
		}
		if (phantom.isRemoved() || phantom.level() != level) {
			phantom = null;
		} else if (phantom.isOver(player)) {
			level.removeEntity(PHANTOM_ID, Entity.RemovalReason.DISCARDED);
			phantom = null;
		}
	}

	/**
	 * A screecher in this client's world only. The crosshair passes through it, so the game never
	 * takes it for the target of an attack or a click, and never tells the server of one.
	 */
	private static final class Phantom extends ScreecherEntity {
		private final PhantomRules rules;
		private int age;
		private int ticksStared;
		private boolean hit;

		private Phantom(ClientLevel level, PhantomPayload payload) {
			super(ModEntities.SCREECHER, level);
			rules = new PhantomRules(payload.vanishDistance(), payload.stareTicks(), payload.lifetimeTicks());
			setId(PHANTOM_ID);
			setColour(payload.colour());
			snapTo(payload.pos(), payload.yaw(), 0);
			// The last of these are where it turned from, as it is drawn part of the way between the two.
			yBodyRot = yHeadRot = payload.yaw();
			yBodyRotO = yHeadRotO = payload.yaw();
			// Otherwise the client would not let the player place a block where it stands.
			blocksBuilding = false;
		}

		/** Counts one more tick, and says whether it is time to vanish. */
		private boolean isOver(LocalPlayer player) {
			age++;
			ticksStared = PhantomRules.ticksStared(ticksStared, isAimedAtBy(player, ClipContext.Block.VISUAL));
			return rules.vanishes(distanceTo(player), ticksStared, age, hit);
		}

		/** Its head follows the player, as that of a real one would. It goes nowhere. */
		@Override
		public void tick() {
			LocalPlayer player = Minecraft.getInstance().player;
			if (player != null) {
				Vec3 way = player.getEyePosition().subtract(getEyePosition());
				yHeadRot = Approach.degrees(yHeadRot, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), getHeadRotSpeed());
				setXRot((float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
			}
			super.tick();
		}

		/** Whether the middle of the player's view is on its body, its head or a claw, with no block of this kind in between. */
		private boolean isAimedAtBy(LocalPlayer player, ClipContext.Block obstacles) {
			Vec3 eyes = player.getEyePosition();
			double reach = eyes.distanceTo(position()) + getBbHeight();
			Vec3 end = eyes.add(player.getViewVector(1).scale(reach));
			return Stream.concat(Stream.of(getBoundingBox()), motion().parts().stream().map(Phantom::toAabb))
					.flatMap(box -> box.clip(eyes, end).stream())
					.anyMatch(point -> level().clip(new ClipContext(eyes, point, obstacles, ClipContext.Fluid.NONE, player))
							.getType() == HitResult.Type.MISS);
		}

		private static AABB toAabb(ScreecherBody.Box box) {
			double half = box.width() / 2;
			return new AABB(box.x() - half, box.y(), box.z() - half, box.x() + half, box.y() + box.height(), box.z() + half);
		}

		@Override
		public boolean isPickable() {
			return false;
		}

		@Override
		public boolean isPushable() {
			return false;
		}

		@Override
		protected void pushEntities() {
			// It is not there to push anyone.
		}
	}
}
