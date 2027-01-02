package io.github.thecrayonlord.eldritchhorror.net;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * Tells a swimmer's client where the kraken takes them, as it is the client that moves the player.
 *
 * @param holds whether it holds them. If not, the rest means nothing
 * @param place where their feet are to end up
 * @param speed how fast they get there, in blocks a tick. 0 if they are only to stay where they are
 */
public record SwimmerHoldPayload(boolean holds, Vec3 place, double speed) implements CustomPacketPayload {
	public static final Type<SwimmerHoldPayload> TYPE = new Type<>(EldritchHorror.id("swimmer_hold"));
	public static final SwimmerHoldPayload FREE = new SwimmerHoldPayload(false, Vec3.ZERO, 0);

	public static final StreamCodec<RegistryFriendlyByteBuf, SwimmerHoldPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, SwimmerHoldPayload::holds,
			Vec3.STREAM_CODEC, SwimmerHoldPayload::place,
			ByteBufCodecs.DOUBLE, SwimmerHoldPayload::speed,
			SwimmerHoldPayload::new);

	/** To be called on both sides, as each needs to know how to read or write it. */
	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
	}

	/** How one who is here moves in the next tick: straight there from wherever they are. */
	public Vec3 step(Vec3 from) {
		Vec3 way = place.subtract(from);
		return way.scale(Math.min(1, speed / Math.max(way.length(), 1e-9)));
	}

	@Override
	public Type<SwimmerHoldPayload> type() {
		return TYPE;
	}
}
