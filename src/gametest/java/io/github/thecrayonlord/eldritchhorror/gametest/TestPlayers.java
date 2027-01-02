package io.github.thecrayonlord.eldritchhorror.gametest;

import com.geckolib.network.packet.entity.EntityAnimTriggerPacket;
import com.mojang.authlib.GameProfile;
import io.github.thecrayonlord.eldritchhorror.net.PhantomPayload;
import io.github.thecrayonlord.eldritchhorror.net.StrangerPayload;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

/**
 * Players that are really on the server's player list, with nobody at the other end. They do
 * not move or fall. Each one must be removed with {@link #leave} before its test ends.
 */
final class TestPlayers {
	private static final Map<UUID, EmbeddedChannel> CHANNELS = new HashMap<>();
	/** How far from the tests their players stand, to be clear of the barriers round each test. */
	private static final int AWAY = 300;
	/** How much land the tests need loaded around the player, in chunks. */
	private static final int LAND_REACH = 5;
	/** Not saved, unlike the game's own ticket for forced chunks: the test world is kept between runs. */
	private static final TicketType LOADED = new TicketType(TicketType.NO_TIMEOUT,
			TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION);

	/** The outer two rings of a ticket's chunks are not close enough to it for entities to move. */
	private static final int TICKET_REACH = LAND_REACH + 2;

	private TestPlayers() {
	}

	static ServerPlayer join(GameTestHelper helper) {
		return join(helper, new GameProfile(UUID.randomUUID(), "test-player"));
	}

	/** Joins with this profile, and with what was saved when it last left. */
	static ServerPlayer join(GameTestHelper helper, GameProfile profile) {
		PlayerList players = helper.getLevel().getServer().getPlayerList();
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), profile,
				cookie.clientInformation());
		players.loadPlayerData(player.nameAndId()).ifPresent(saved -> player.load(
				TagValueInput.create(ProblemReporter.DISCARDING, player.registryAccess(), saved)));
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		CHANNELS.put(profile.id(), new EmbeddedChannel(connection));
		players.placeNewPlayer(connection, player, cookie);
		return player;
	}

	/** Joins a player in the open air, high above the test. */
	static ServerPlayer joinOnSurface(GameTestHelper helper) {
		ServerPlayer player = join(helper);
		moveTo(player, helper.absoluteVec(new Vec3(0.5, 40, 0.5)));
		return player;
	}

	/** Joins a player on bare land well away from the test, and has them leave before it times out. */
	static ServerPlayer joinFarOff(GameTestHelper helper) {
		ServerPlayer player = join(helper,
				new GameProfile(UUID.randomUUID(), "hunt" + UUID.randomUUID().toString().substring(0, 8)));
		leaveBeforeTimeout(helper, player);
		BlockPos spot = helper.absolutePos(BlockPos.ZERO).offset(-AWAY, 0, -AWAY);
		moveTo(player, Vec3.atBottomCenterOf(spot.atY(0)));
		return player;
	}

	/**
	 * Loads the land within reach of a spawn, as the game test server loads next to nothing around its
	 * players, and returns its chunks. It stays loaded: unloading this much would hold up the chunks
	 * that the next tests wait for, while the clock that they have set runs on.
	 */
	static List<ChunkPos> loadLandAround(ServerLevel level, ServerPlayer player) {
		return loadLandAround(level, player.chunkPosition());
	}

	/** As {@link #loadLandAround(ServerLevel, ServerPlayer)}, around a chunk where there need be no player. */
	static List<ChunkPos> loadLandAround(ServerLevel level, ChunkPos center) {
		int reach = TICKET_REACH;
		level.getChunkSource().addTicketWithRadius(LOADED, center, reach);
		// Wait for it here, as ticks are far shorter than usual in game tests.
		ChunkPos.rangeClosed(center, reach).forEach(chunk -> level.getChunk(chunk.x(), chunk.z()));
		return ChunkPos.rangeClosed(center, LAND_REACH).toList();
	}

	static void moveTo(ServerPlayer player, Vec3 pos) {
		player.snapTo(pos.x, pos.y, pos.z, 0, 0);
	}

	/** Puts the player on this, past all that would keep them from it. */
	static void seat(ServerPlayer player, Entity vehicle) {
		try {
			Field riding = Entity.class.getDeclaredField("vehicle");
			riding.setAccessible(true);
			riding.set(player, vehicle);
			Method add = Entity.class.getDeclaredMethod("addPassenger", Entity.class);
			add.setAccessible(true);
			add.invoke(vehicle, player);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/**
	 * Has the server take the player, and what they ride, to hang in the air by themselves. It finds that out only if its
	 * settings forbid flying, which those of a server for tests do not.
	 */
	static void seemToFly(ServerPlayer player) {
		try {
			for (String name : List.of("clientIsFloating", "clientVehicleIsFloating")) {
				Field floating = ServerGamePacketListenerImpl.class.getDeclaredField(name);
				floating.setAccessible(true);
				floating.setBoolean(player.connection, true);
			}
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Lets go of land that {@link #loadLandAround(ServerLevel, ChunkPos)} loaded, which then unloads. */
	static void unloadLandAround(ServerLevel level, ChunkPos center) {
		level.getChunkSource().removeTicketWithRadius(LOADED, center, TICKET_REACH);
	}

	/** Lets go of all the land that {@link #loadLandAround(ServerLevel, ChunkPos)} loaded but the chunk in its middle. */
	static void holdOnly(ServerLevel level, ChunkPos center) {
		level.getChunkSource().addTicketWithRadius(LOADED, center, 0);
		unloadLandAround(level, center);
	}

	static void letGoOfOnly(ServerLevel level, ChunkPos center) {
		level.getChunkSource().removeTicketWithRadius(LOADED, center, 0);
	}

	/** Answers the server's last teleport of this player, as a client does. Until then it ignores how they move. */
	static void acceptTeleport(ServerPlayer player) {
		List<ClientboundPlayerPositionPacket> teleports = takePacketsSentTo(player, ClientboundPlayerPositionPacket.class);
		if (!teleports.isEmpty()) {
			player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(teleports.getLast().id(),
					player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot()));
		}
	}

	/** The sound packets sent down this player's connection since any packets were last asked for. */
	static List<ClientboundSoundPacket> takeSoundsSentTo(ServerPlayer player) {
		return takePacketsSentTo(player, ClientboundSoundPacket.class);
	}

	/** The phantoms sent down this player's connection since any packets were last asked for. */
	static List<PhantomPayload> takePhantomsSentTo(ServerPlayer player) {
		return takePayloadsSentTo(player, PhantomPayload.class);
	}

	/** What was sent of the stranger down this player's connection since any packets were last asked for. */
	static List<StrangerPayload> takeStrangersSentTo(ServerPlayer player) {
		return takePayloadsSentTo(player, StrangerPayload.class);
	}

	/** How many attack animations of this entity were sent down this player's connection since any packets were last asked for. */
	static long takeBlowsSentTo(ServerPlayer player, Entity attacker) {
		return takePayloadsSentTo(player, EntityAnimTriggerPacket.class).stream()
				.filter(sent -> sent.entityId() == attacker.getId() && sent.animName().equals("attack")).count();
	}

	private static <T extends CustomPacketPayload> List<T> takePayloadsSentTo(ServerPlayer player, Class<T> type) {
		return takePacketsSentTo(player, ClientboundCustomPayloadPacket.class).stream()
				.map(ClientboundCustomPayloadPacket::payload)
				.filter(type::isInstance)
				.map(type::cast)
				.toList();
	}

	/** The packets of this type since last asked. Those of any other type are dropped. */
	static <T> List<T> takePacketsSentTo(ServerPlayer player, Class<T> type) {
		EmbeddedChannel channel = CHANNELS.get(player.getUUID());
		// The server holds packets back until the end of its tick.
		channel.flush();
		List<T> packets = new ArrayList<>();
		for (Object packet = channel.readOutbound(); packet != null; packet = channel.readOutbound()) {
			if (type.isInstance(packet)) {
				packets.add(type.cast(packet));
			}
		}
		return packets;
	}

	/** Removes the player if they are still on, even if they have respawned or rejoined as a new entity. */
	static void leave(ServerPlayer player) {
		PlayerList players = player.level().getServer().getPlayerList();
		ServerPlayer current = players.getPlayer(player.getUUID());
		if (current != null) {
			players.remove(current);
		}
		CHANNELS.remove(player.getUUID());
	}

	/** A step of a test that runs over several ticks. If it fails, these players leave. */
	static Runnable step(Runnable body, ServerPlayer... players) {
		return () -> {
			boolean done = false;
			try {
				body.run();
				done = true;
			} finally {
				if (!done) {
					List.of(players).forEach(TestPlayers::leave);
				}
			}
		};
	}

	/** Makes the player leave just before the test times out, if it is still waiting for something by then. */
	static void leaveBeforeTimeout(GameTestHelper helper, ServerPlayer player) {
		helper.runBeforeTestEnd(() -> leave(player));
	}
}
