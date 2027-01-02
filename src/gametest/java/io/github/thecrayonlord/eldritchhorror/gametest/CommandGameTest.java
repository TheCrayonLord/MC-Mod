package io.github.thecrayonlord.eldritchhorror.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.Adaptations;
import io.github.thecrayonlord.eldritchhorror.core.DamageKind;
import io.github.thecrayonlord.eldritchhorror.world.DeepOneDirector;
import io.github.thecrayonlord.eldritchhorror.world.GauntDirector;
import io.github.thecrayonlord.eldritchhorror.world.KrakenDirector;
import io.github.thecrayonlord.eldritchhorror.world.NightTracker;
import io.github.thecrayonlord.eldritchhorror.world.Omens;
import io.github.thecrayonlord.eldritchhorror.world.PlayerHorror;
import io.github.thecrayonlord.eldritchhorror.world.StrangerDirector;
import io.github.thecrayonlord.eldritchhorror.world.WorldHorror;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Tests of {@code /eldritch}. Any that moves the clock puts it back within the same tick. */
public class CommandGameTest {
	private static final long NOON = 6000;
	private static final long DUSK = 13000;

	/** Collects the replies to a command, as translation keys and their arguments. */
	private static final class Replies implements CommandSource {
		private final List<TranslatableContents> received = new ArrayList<>();

		@Override
		public void sendSystemMessage(Component message) {
			// A failure arrives wrapped in an empty component that colours it.
			Component inner = message.getSiblings().isEmpty() ? message : message.getSiblings().getFirst();
			// The line that points at a mistake in a command is plain text.
			if (inner.getContents() instanceof TranslatableContents contents) {
				received.add(contents);
			}
		}

		@Override
		public boolean acceptsSuccess() {
			return true;
		}

		@Override
		public boolean acceptsFailure() {
			return true;
		}

		@Override
		public boolean shouldInformAdmins() {
			return true;
		}
	}

	/** Runs the body for a player on the surface with a name of their own, and for an operator's replies. */
	private static void withPlayer(GameTestHelper helper, BiConsumer<ServerPlayer, String> body) {
		String name = "cmd" + UUID.randomUUID().toString().substring(0, 8);
		ServerPlayer player = TestPlayers.join(helper, new GameProfile(UUID.randomUUID(), name));
		long before = helper.getLevel().getOverworldClockTime();
		try {
			TestPlayers.moveTo(player, helper.absoluteVec(new Vec3(0.5, 40, 0.5)));
			body.accept(player, name);
		} finally {
			helper.setTime(before);
			TestPlayers.leave(player);
		}
		helper.succeed();
	}

	private static CommandSourceStack source(GameTestHelper helper, Replies replies, PermissionSet permissions) {
		return helper.getLevel().getServer().createCommandSourceStack()
				.withSource(replies)
				.withPermission(permissions);
	}

	/** Runs the command; false if the game would not accept it from this source. */
	private static boolean accepts(CommandSourceStack source, String command) {
		List<Integer> results = new ArrayList<>();
		// Only a command that gets as far as running reports a result.
		source.getServer().getCommands().performPrefixedCommand(
				source.withCallback((success, result) -> results.add(result)), command);
		return !results.isEmpty();
	}

	/** Runs the command as an operator and returns the key of its one reply. */
	static String run(GameTestHelper helper, String command) {
		return replyTo(helper, command).getKey();
	}

	/** As {@link #run}, but returns the reply in words. */
	static String runForText(GameTestHelper helper, String command) {
		return MutableComponent.create(replyTo(helper, command)).getString();
	}

	/** What the status of this player says of the kraken. */
	static String statusOfKraken(GameTestHelper helper, String name) {
		return statusOf(helper, name, "kraken");
	}

	private static String statusOf(GameTestHelper helper, String name, String creature) {
		Replies replies = new Replies();
		accepts(source(helper, replies, LevelBasedPermissionSet.GAMEMASTER), "eldritch status " + name);
		return replies.received.stream().filter(line -> line.getKey().equals("commands.eldritchhorror.status." + creature))
				.map(line -> MutableComponent.create(line).getString()).findFirst().orElse("nothing");
	}

	private static TranslatableContents replyTo(GameTestHelper helper, String command) {
		Replies replies = new Replies();
		helper.assertTrue(accepts(source(helper, replies, LevelBasedPermissionSet.GAMEMASTER), command),
				"an operator should be able to run " + command);
		helper.assertValueEqual(replies.received.size(), 1, "replies to " + command);
		return replies.received.getFirst();
	}

	static void refused(GameTestHelper helper, String command) {
		helper.assertFalse(accepts(source(helper, new Replies(), LevelBasedPermissionSet.GAMEMASTER), command),
				command + " should be refused");
	}

	private static PlayerHorror state(double count, int stage, boolean omenPending, double sanity) {
		return new PlayerHorror(count, stage, omenPending, sanity, -1, 0, 0, 0, false);
	}

	@GameTest
	public void setCountDoesNotSkipOmen(GameTestHelper helper) {
		withPlayer(helper, (player, name) -> {
			helper.setTime(NOON);
			PlayerHorror.set(player, state(5, 1, true, 30));
			run(helper, "eldritch count set " + name + " 12");
			helper.assertValueEqual(PlayerHorror.get(player), state(12, 1, false, 30), "state after count set");

			helper.setTime(DUSK);
			NightTracker.tick(player);
			helper.assertValueEqual(PlayerHorror.get(player).stage(), 1, "stage at the next dusk");
			helper.assertTrue(PlayerHorror.get(player).omenPending(), "that dusk should bring the omen");
			refused(helper, "eldritch count set " + name + " -1");
		});
	}

	@GameTest
	public void setStageClearsTheOmen(GameTestHelper helper) {
		withPlayer(helper, (player, name) -> {
			int last = EldritchHorror.config().nights().stageThresholds().size() + 1;
			PlayerHorror.set(player, state(5, 1, true, 30));
			run(helper, "eldritch stage set " + name + " " + last);
			helper.assertValueEqual(PlayerHorror.get(player), state(5, last, false, 30), "state after stage set");
			refused(helper, "eldritch stage set " + name + " 0");
			refused(helper, "eldritch stage set " + name + " " + (last + 1));
		});
	}

	@GameTest
	public void setSanityStaysInRange(GameTestHelper helper) {
		withPlayer(helper, (player, name) -> {
			double max = EldritchHorror.config().sanity().sanityMax();
			PlayerHorror.set(player, state(5, 1, true, 30));
			run(helper, "eldritch sanity set " + name + " 0");
			helper.assertValueEqual(PlayerHorror.get(player), state(5, 1, true, 0), "state after sanity set");
			run(helper, "eldritch sanity set " + name + " " + max);
			helper.assertValueEqual(PlayerHorror.get(player).sanity(), max, "sanity");
			refused(helper, "eldritch sanity set " + name + " -1");
			refused(helper, "eldritch sanity set " + name + " " + (max + 1));
		});
	}

	@GameTest
	public void omenCommandBringsTheOmen(GameTestHelper helper) {
		withPlayer(helper, (player, name) -> {
			helper.setTime(DUSK);
			NightTracker.tick(player);
			helper.assertFalse(Omens.isActive(player), "no omen yet");
			run(helper, "eldritch omen " + name);
			helper.assertTrue(PlayerHorror.get(player).omenPending(), "omen pending");
			helper.assertTrue(Omens.isActive(player), "omen night");
			helper.assertValueEqual(PlayerHorror.get(player).stage(), 1, "stage");

			int last = EldritchHorror.config().nights().stageThresholds().size() + 1;
			PlayerHorror.set(player, state(100, last, false, 30));
			helper.assertValueEqual(run(helper, "eldritch omen " + name),
					"commands.eldritchhorror.omen.last_stage", "reply at the last stage");
			helper.assertFalse(PlayerHorror.get(player).omenPending(), "nothing further to foretell");
		});
	}

	/** Otherwise surfacing would take the omen as already seen, and begin the next stage the same night. */
	@GameTest
	public void omenCommandStandsInForTheDuskStillToCome(GameTestHelper helper) {
		withPlayer(helper, (player, name) -> {
			Vec3 surface = player.position();
			TestPlayers.moveTo(player, new Vec3(surface.x, helper.getLevel().getMinY() - 1, surface.z));
			PlayerHorror.set(player, state(5, 1, false, 30));
			helper.setTime(DUSK);
			run(helper, "eldritch omen " + name);
			helper.assertTrue(PlayerHorror.get(player).omenPending(), "omen pending");
			TestPlayers.moveTo(player, surface);
			NightTracker.sample(player);
			helper.assertValueEqual(PlayerHorror.get(player).stage(), 1, "stage after surfacing");
			helper.assertTrue(PlayerHorror.get(player).omenPending(), "omen still pending");
		});
	}

	@GameTest
	public void omenRefusedByDay(GameTestHelper helper) {
		withPlayer(helper, (player, name) -> {
			helper.setTime(NOON);
			PlayerHorror.set(player, state(0, 1, false, 30));
			helper.assertValueEqual(run(helper, "eldritch omen " + name),
					"commands.eldritchhorror.omen.day", "reply by day");
			helper.assertFalse(PlayerHorror.get(player).omenPending(), "a stage must not follow without an omen night");
		});
	}

	@GameTest
	public void statusShowsTheHiddenState(GameTestHelper helper) {
		withPlayer(helper, (player, name) -> {
			PlayerHorror.set(player, state(12.25, 3, true, 41.5));
			StrangerDirector.setTicksUntilNext(player, 61 * 20 + 1);
			GauntDirector.setTicksUntilNext(player, 90 * 20 + 1);
			DeepOneDirector.setTicksUntilNext(player, 100 * 20);
			DeepOneDirector.setGrudge(player, 2);
			KrakenDirector.setTicksUntilNext(player, 70 * 20 + 1);
			KrakenDirector.setTicksUntilTaken(player, 30 * 20 + 1);
			Replies replies = new Replies();
			CommandSourceStack self = player.createCommandSourceStack()
					.withSource(replies)
					.withPermission(LevelBasedPermissionSet.GAMEMASTER);
			helper.assertTrue(accepts(self, "eldritch status"), "status of oneself");
			helper.assertTrue(accepts(self, "eldritch status " + name), "status by name");
			helper.assertValueEqual(replies.received.size(), 12, "lines of reply");
			for (int i = 0; i < 12; i += 6) {
				TranslatableContents reply = replies.received.get(i);
				helper.assertValueEqual(reply.getKey(), "commands.eldritchhorror.status", "reply");
				Object[] args = reply.getArgs();
				helper.assertValueEqual(args[1], "12.25", "count");
				helper.assertValueEqual(args[2], 3, "stage");
				helper.assertValueEqual(((TranslatableContents) ((Component) args[3]).getContents()).getKey(),
						"gui.yes", "omen pending");
				helper.assertValueEqual(args[4], "41.50", "sanity");

				TranslatableContents stranger = replies.received.get(i + 1);
				helper.assertValueEqual(stranger.getKey(), "commands.eldritchhorror.status.stranger", "second line");
				helper.assertValueEqual(stranger.getArgs()[1], 62, "seconds until the next sighting");

				TranslatableContents gaunt = replies.received.get(i + 2);
				helper.assertValueEqual(gaunt.getKey(), "commands.eldritchhorror.status.gaunt", "third line");
				helper.assertValueEqual(gaunt.getArgs()[1], 91, "seconds until the next night-gaunt");

				TranslatableContents deepOnes = replies.received.get(i + 3);
				helper.assertValueEqual(deepOnes.getKey(), "commands.eldritchhorror.status.deepone", "fourth line");
				helper.assertValueEqual(deepOnes.getArgs()[1], 2, "grudge");
				helper.assertValueEqual(deepOnes.getArgs()[2], (int) Math.round(
						100 * (1 - 2 * EldritchHorror.config().deepOne().grudgeHaste())), "seconds until the next raid");

				TranslatableContents kraken = replies.received.get(i + 4);
				helper.assertValueEqual(kraken.getKey(), "commands.eldritchhorror.status.kraken", "fifth line");
				helper.assertValueEqual(kraken.getArgs()[1], 71, "seconds afloat until the next encounter");
				helper.assertValueEqual(kraken.getArgs()[2], 31, "seconds of swimming until it comes for them");
				helper.assertValueEqual(kraken.getArgs()[3], 0, "seconds of grace");

				helper.assertValueEqual(replies.received.get(i + 5).getKey(), "commands.eldritchhorror.status.screecher",
						"sixth line");
			}
		});
	}

	/** Those that count, as there may be more saved than the limit allows. */
	@GameTest
	public void statusListsWhatTheScreecherResists(GameTestHelper helper) {
		withPlayer(helper, (player, name) -> {
			WorldHorror world = WorldHorror.get(helper.getLevel().getServer());
			WorldState before = WorldState.of(world);
			try {
				world.setAdaptations(Adaptations.none());
				helper.assertValueEqual(statusOf(helper, name, "screecher"),
						"The screecher: driven off 0 times, resists nothing", "status of a new world");
				world.setAdaptations(new Adaptations(List.of(DamageKind.OTHER, DamageKind.MELEE, DamageKind.FIRE,
						DamageKind.MELEE, DamageKind.PROJECTILE, DamageKind.EXPLOSION), 7));
				helper.assertValueEqual(statusOf(helper, name, "screecher"), "The screecher: driven off 7 times, "
						+ "resists (oldest first) blows, fire, blows, projectiles, explosions", "status with too many");
				world.setAdaptations(new Adaptations(List.of(DamageKind.MAGIC, DamageKind.OTHER), 2));
				helper.assertValueEqual(statusOf(helper, name, "screecher"), "The screecher: driven off 2 times, "
						+ "resists (oldest first) magic, other harm", "status with the other kinds");
			} finally {
				before.restore(world);
			}
		});
	}

	@GameTest
	public void strangerNeedsCover(GameTestHelper helper) {
		withPlayer(helper, (player, name) -> {
			// In solid rock, in the lowest layer of the world, from where nothing can be seen.
			TestPlayers.moveTo(player, new Vec3(player.getX(), helper.getLevel().getMinY() - 1, player.getZ()));
			helper.assertValueEqual(run(helper, "eldritch stranger appear " + name),
					"commands.eldritchhorror.stranger.no_cover", "reply with no cover about");
			helper.assertFalse(StrangerDirector.hasSighting(player), "nothing should appear");
		});
	}

	@GameTest
	public void strangerNeedsAWindow(GameTestHelper helper) {
		withPlayer(helper, (player, name) -> {
			// In the open air, high above the test.
			helper.assertValueEqual(run(helper, "eldritch stranger window " + name),
					"commands.eldritchhorror.stranger.no_window", "reply with no window about");
			helper.assertFalse(StrangerDirector.hasSighting(player), "nothing should appear");
		});
	}

	@GameTest
	public void strangerComesOnlyToSomeoneWhoIsThere(GameTestHelper helper) {
		withPlayer(helper, (player, name) -> {
			player.setGameMode(GameType.SPECTATOR);
			assertStrangerWillNotCome(helper, name, "a spectator");
			player.setGameMode(GameType.SURVIVAL);
			player.setHealth(0);
			assertStrangerWillNotCome(helper, name, "the dead");
			player.setHealth(20);
			player.teleportTo(helper.getLevel().getServer().getLevel(Level.NETHER), 0.5, 64, 0.5, Set.of(), 0, 0, true);
			assertStrangerWillNotCome(helper, name, "someone in the Nether");
		});
	}

	private static void assertStrangerWillNotCome(GameTestHelper helper, String name, String whom) {
		for (String place : List.of("appear", "window")) {
			helper.assertValueEqual(run(helper, "eldritch stranger " + place + " " + name),
					"commands.eldritchhorror.stranger.not_now", "reply to " + place + " for " + whom);
		}
	}

	@GameTest
	public void nonOperatorRefused(GameTestHelper helper) {
		withPlayer(helper, (player, name) -> {
			PlayerHorror before = state(5, 1, false, 30);
			PlayerHorror.set(player, before);
			List<String> commands = List.of(
					"eldritch status", "eldritch status " + name,
					"eldritch count set " + name + " 12", "eldritch stage set " + name + " 3",
					"eldritch sanity set " + name + " 50", "eldritch omen " + name,
					"eldritch screecher summon " + name, "eldritch screecher visit " + name,
					"eldritch screecher dismiss", "eldritch stranger appear " + name,
					"eldritch stranger window " + name, "eldritch gaunt summon " + name,
					"eldritch deepone raid " + name, "eldritch deepone grudge " + name + " 1",
					"eldritch kraken rise " + name, "eldritch kraken end " + name);
			Replies replies = new Replies();
			// The player as they are, and one permission level short.
			List<CommandSourceStack> sources = List.of(
					player.createCommandSourceStack().withSource(replies),
					source(helper, replies, LevelBasedPermissionSet.MODERATOR));
			for (CommandSourceStack source : sources) {
				for (String command : commands) {
					helper.assertFalse(accepts(source, command), command + " should be refused");
				}
			}
			helper.assertValueEqual(PlayerHorror.get(player), before, "state");
			helper.assertValueEqual(DeepOneDirector.grudge(player), 0, "grudge");
			helper.assertTrue(replies.received.stream().noneMatch(reply -> reply.getKey().contains(EldritchHorror.MOD_ID)),
					"nothing from the mod should be said to them");
		});
	}
}
