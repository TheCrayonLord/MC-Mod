package io.github.thecrayonlord.eldritchhorror.net;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherColour;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Tells one client to show its player a phantom: a screecher that is not there. The server keeps
 * no record of it, so this carries all that the client needs to know when it vanishes.
 *
 * @param pos where its feet are
 * @param yaw which way it faces, in degrees
 * @param lifetimeTicks how long it lasts if left alone
 * @param vanishDistance how near the player can come to it, in blocks
 * @param stareTicks how long the player can look straight at it
 * @param colour that of a real one that appeared there
 */
public record PhantomPayload(Vec3 pos, float yaw, int lifetimeTicks, int vanishDistance, int stareTicks,
		ScreecherColour colour)
		implements CustomPacketPayload {
	public static final Type<PhantomPayload> TYPE = new Type<>(EldritchHorror.id("phantom"));

	public static final StreamCodec<RegistryFriendlyByteBuf, PhantomPayload> CODEC = StreamCodec.composite(
			Vec3.STREAM_CODEC, PhantomPayload::pos,
			ByteBufCodecs.FLOAT, PhantomPayload::yaw,
			ByteBufCodecs.VAR_INT, PhantomPayload::lifetimeTicks,
			ByteBufCodecs.VAR_INT, PhantomPayload::vanishDistance,
			ByteBufCodecs.VAR_INT, PhantomPayload::stareTicks,
			ByteBufCodecs.VAR_INT.map(ScreecherColour::byId, ScreecherColour::ordinal), PhantomPayload::colour,
			PhantomPayload::new);

	/** To be called on both sides, as each needs to know how to read or write it. */
	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
	}

	@Override
	public Type<PhantomPayload> type() {
		return TYPE;
	}
}
