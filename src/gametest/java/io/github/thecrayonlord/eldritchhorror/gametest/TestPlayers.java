package io.github.thecrayonlord.eldritchhorror.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

/**
 * Players that are really on the server's player list, with nobody at the other end. They do
 * not move or fall. Each one must be removed with {@link #leave} before its test ends.
 */
final class TestPlayers {
	private static final Map<UUID, EmbeddedChannel> CHANNELS = new HashMap<>();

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

	static void moveTo(ServerPlayer player, Vec3 pos) {
		player.snapTo(pos.x, pos.y, pos.z, 0, 0);
	}

	/** The sound packets sent down this player's connection since this was last asked. */
	static List<ClientboundSoundPacket> takeSoundsSentTo(ServerPlayer player) {
		EmbeddedChannel channel = CHANNELS.get(player.getUUID());
		// The server holds packets back until the end of its tick.
		channel.flush();
		List<ClientboundSoundPacket> sounds = new ArrayList<>();
		for (Object packet = channel.readOutbound(); packet != null; packet = channel.readOutbound()) {
			if (packet instanceof ClientboundSoundPacket sound) {
				sounds.add(sound);
			}
		}
		return sounds;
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
