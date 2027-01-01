package io.github.thecrayonlord.eldritchhorror.net;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Tells one client how its player's sighting of the stranger goes. The server runs the sighting,
 * and the client only shows it. Each one carries the whole sighting; only the action changes.
 *
 * @param action {@link #APPEAR}, {@link #SLIP} or {@link #GONE}
 * @param peek where its feet are while it watches, half hidden
 * @param hide where its feet are once it has slipped out of sight
 * @param yaw which way it faces as it watches, in degrees
 * @param form the ordinal of its {@link io.github.thecrayonlord.eldritchhorror.core.StrangerForm}
 * @param slipTicks how long it takes to slip from one place to the other
 */
public record StrangerPayload(int action, Vec3 peek, Vec3 hide, float yaw, int form, int slipTicks)
		implements CustomPacketPayload {
	public static final int APPEAR = 0;
	public static final int SLIP = 1;
	public static final int GONE = 2;

	public static final Type<StrangerPayload> TYPE = new Type<>(EldritchHorror.id("stranger"));

	public static final StreamCodec<RegistryFriendlyByteBuf, StrangerPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, StrangerPayload::action,
			Vec3.STREAM_CODEC, StrangerPayload::peek,
			Vec3.STREAM_CODEC, StrangerPayload::hide,
			ByteBufCodecs.FLOAT, StrangerPayload::yaw,
			ByteBufCodecs.VAR_INT, StrangerPayload::form,
			ByteBufCodecs.VAR_INT, StrangerPayload::slipTicks,
			StrangerPayload::new);

	/** To be called on both sides, as each needs to know how to read or write it. */
	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
	}

	@Override
	public Type<StrangerPayload> type() {
		return TYPE;
	}
}
