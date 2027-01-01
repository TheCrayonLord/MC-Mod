package io.github.thecrayonlord.eldritchhorror.net;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Tells a rider's client how much the boat they are in is hindered, as it is the client that moves the boat.
 *
 * @param factor the share of its speed that the boat keeps: 1 if it is free, 0 if it cannot move
 */
public record BoatHoldPayload(int boatId, float factor) implements CustomPacketPayload {
	public static final Type<BoatHoldPayload> TYPE = new Type<>(EldritchHorror.id("boat_hold"));

	public static final StreamCodec<RegistryFriendlyByteBuf, BoatHoldPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, BoatHoldPayload::boatId,
			ByteBufCodecs.FLOAT, BoatHoldPayload::factor,
			BoatHoldPayload::new);

	/** To be called on both sides, as each needs to know how to read or write it. */
	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
	}

	@Override
	public Type<BoatHoldPayload> type() {
		return TYPE;
	}
}
