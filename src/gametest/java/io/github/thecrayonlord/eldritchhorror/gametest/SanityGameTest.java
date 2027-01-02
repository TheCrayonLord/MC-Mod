package io.github.thecrayonlord.eldritchhorror.gametest;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.world.NightTracker;
import io.github.thecrayonlord.eldritchhorror.world.Omens;
import io.github.thecrayonlord.eldritchhorror.world.PlayerHorror;
import io.github.thecrayonlord.eldritchhorror.world.SanityTicker;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Tests of hidden sanity. All but the live one do their work within one tick and put the clock
 * back, so that tests running side by side do not disturb each other.
 */
public class SanityGameTest {
	private static final long NOON = 6000;
	private static final long MIDNIGHT = 18000;
	private static final long DAWN = 24000;
	private static final List<String> FALSE_SOUNDS = List.of("whisper", "false_footsteps");

	private static void setSanity(ServerPlayer player, double sanity) {
		PlayerHorror.set(player, new PlayerHorror(0, 1, false, sanity, -1, 0, 0, 0, false));
	}

	private static double sanity(ServerPlayer player) {
		return PlayerHorror.get(player).sanity();
	}

	private static void atTime(GameTestHelper helper, long time, Runnable body) {
		long before = helper.getLevel().getOverworldClockTime();
		helper.setTime(time);
		try {
			body.run();
		} finally {
			helper.setTime(before);
		}
	}

	/** The mod's own sounds sent to this player since last asked, by name. */
	private static List<String> takeModSounds(ServerPlayer player) {
		return TestPlayers.takeSoundsSentTo(player).stream()
				.map(packet -> packet.getSound().value().location())
				.filter(id -> id.getNamespace().equals(EldritchHorror.MOD_ID))
				.map(id -> id.getPath())
				.toList();
	}

	/** Lets this many seconds pass for the player, holding their sanity still. */
	private static List<String> soundsOver(int seconds, ServerPlayer player, double sanity) {
		for (int i = 0; i < seconds; i++) {
			setSanity(player, sanity);
			SanityTicker.tick(player);
		}
		return takeModSounds(player);
	}

	private static void assertClose(GameTestHelper helper, double expected, double actual, String what) {
		helper.assertTrue(Math.abs(expected - actual) < 1e-6, what + " should be " + expected + ", was " + actual);
	}

	@GameTest
	public void sleepRestores(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.joinOnSurface(helper);
		try {
			atTime(helper, MIDNIGHT, () -> {
				NightTracker.tick(player);
				setSanity(player, 40);
				helper.setTime(DAWN);
				NightTracker.sleptThrough(player);
				helper.assertValueEqual(sanity(player), 75.0, "sanity after sleeping");
			});
		} finally {
			TestPlayers.leave(player);
		}
		helper.succeed();
	}

	@GameTest
	public void effectsArePrivate(GameTestHelper helper) {
		ServerPlayer troubled = TestPlayers.joinOnSurface(helper);
		ServerPlayer calm = TestPlayers.joinOnSurface(helper);
		try {
			setSanity(troubled, 10);
			atTime(helper, MIDNIGHT, () -> {
				takeModSounds(troubled);
				takeModSounds(calm);
				SanityTicker.forceEffects(troubled);
				SanityTicker.forceEffects(calm);
			});
			List<String> heard = takeModSounds(troubled);
			helper.assertValueEqual(heard.size(), 2, "sounds heard at low sanity");
			helper.assertTrue(FALSE_SOUNDS.contains(heard.get(0)), "the first should be a small sound: " + heard);
			helper.assertValueEqual(heard.get(1), "screech_far", "the second sound");
			helper.assertValueEqual(takeModSounds(calm), List.of(), "sounds heard by the player beside them");
		} finally {
			TestPlayers.leave(troubled);
			TestPlayers.leave(calm);
		}
		helper.succeed();
	}

	@GameTest
	public void falseSoundsComeAtTheirIntervals(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		ServerPlayer player = TestPlayers.joinOnSurface(helper);
		try {
			atTime(helper, MIDNIGHT, () -> {
				helper.assertValueEqual(soundsOver(c.falseSenses().falseSoundMaxSeconds(), player, 80), List.of(),
				"sounds when sane");

				helper.assertValueEqual(soundsOver(c.falseSenses().falseSoundMinSeconds() - 1, player, 60), List.of(),
				"sounds too early");
				List<String> heard = soundsOver(20 * c.falseSenses().falseSoundMaxSeconds(), player, 60);
				int most = 20 * c.falseSenses().falseSoundMaxSeconds() / c.falseSenses().falseSoundMinSeconds() + 1;
				helper.assertTrue(heard.size() >= 20 && heard.size() <= most, "wrong number of sounds: " + heard.size());
				helper.assertTrue(FALSE_SOUNDS.containsAll(heard), "only small sounds in the first tier: " + heard);
				helper.assertTrue(heard.containsAll(FALSE_SOUNDS), "both small sounds should be heard: " + heard);
			});
		} finally {
			TestPlayers.leave(player);
		}
		helper.succeed();
	}

	@GameTest
	public void falseScreechesComeOnlyAtNight(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		ServerPlayer player = TestPlayers.joinOnSurface(helper);
		try {
			atTime(helper, NOON, () -> {
				helper.assertFalse(soundsOver(2 * c.falseSenses().falseScreechMaxSeconds(), player, 30).contains("screech_far"),
						"no false screech by day");
				helper.setTime(MIDNIGHT);
				helper.assertFalse(soundsOver(c.falseSenses().falseScreechMinSeconds() - 1, player, 30).contains("screech_far"),
						"no false screech too early in the night");
				long screeches = soundsOver(4 * c.falseSenses().falseScreechMaxSeconds(), player, 30).stream()
						.filter("screech_far"::equals).count();
				helper.assertTrue(screeches >= 4 && screeches <= 11, "wrong number of screeches: " + screeches);
			});
		} finally {
			TestPlayers.leave(player);
		}
		helper.succeed();
	}

	@GameTest
	public void falseScreechesInTheNetherComeMoreSlowly(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		ServerPlayer player = TestPlayers.joinOnSurface(helper);
		try {
			atTime(helper, MIDNIGHT, () -> {
				goTo(helper, player, Level.NETHER);
				int earliest = 4 * c.falseSenses().falseScreechMinSeconds();
				int latest = 4 * c.falseSenses().falseScreechMaxSeconds();
				helper.assertFalse(soundsOver(earliest - 1, player, 30).contains("screech_far"),
						"no false screech too early");
				long screeches = soundsOver(4 * latest, player, 30).stream().filter("screech_far"::equals).count();
				helper.assertTrue(screeches >= 4 && screeches <= 4 * latest / earliest + 1,
						"wrong number of screeches: " + screeches);

				SanityTicker.forceEffects(player);
				helper.assertTrue(takeModSounds(player).contains("screech_far"), "one can be brought on at once");
				helper.setTime(NOON);
				SanityTicker.forceEffects(player);
				helper.assertFalse(takeModSounds(player).contains("screech_far"), "but not by day");
			});
		} finally {
			TestPlayers.leave(player);
		}
		helper.succeed();
	}

	/** High in the air, where there is neither light nor fire. */
	private static void goTo(GameTestHelper helper, ServerPlayer player, ResourceKey<Level> dimension) {
		ServerLevel level = helper.getLevel().getServer().getLevel(dimension);
		player.teleportTo(level, 0.5, 200, 0.5, Set.of(), 0, 0, true);
		helper.assertTrue(player.level() == level, "the player should be elsewhere");
	}

	@GameTest
	public void nightInTheNetherWearsOnTheMindAtItsRate(GameTestHelper helper) {
		HorrorConfig none = StrangerScene.configWith("{\"otherDimensionNightRate\": 0}");
		ServerPlayer player = TestPlayers.joinOnSurface(helper);
		try {
			atTime(helper, MIDNIGHT, () -> {
				for (ResourceKey<Level> dimension : List.of(Level.NETHER, Level.END)) {
					String where = " in " + dimension.identifier();
					goTo(helper, player, dimension);
					helper.setTime(MIDNIGHT);
					setSanity(player, 50);
					SanityTicker.tick(player);
					assertClose(helper, 50 - 1.5 / 4 / 60, sanity(player), "sanity by night" + where);

					setSanity(player, 50);
					SanityTicker.tick(player, none);
					assertClose(helper, 50, sanity(player), "sanity by night at a rate of 0" + where);

					helper.setTime(NOON);
					setSanity(player, 50);
					SanityTicker.tick(player);
					assertClose(helper, 50, sanity(player), "sanity by day" + where);
				}
			});
		} finally {
			TestPlayers.leave(player);
		}
		helper.succeed();
	}

	@GameTest
	public void falseSoundsAreNearAndAudible(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		ServerPlayer player = TestPlayers.joinOnSurface(helper);
		try {
			setSanity(player, 30);
			atTime(helper, MIDNIGHT, () -> {
				TestPlayers.takeSoundsSentTo(player);
				for (int i = 0; i < 50; i++) {
					SanityTicker.forceEffects(player);
				}
			});
			int heard = 0;
			for (ClientboundSoundPacket packet : TestPlayers.takeSoundsSentTo(player)) {
				var sound = packet.getSound().value();
				if (!sound.location().getNamespace().equals(EldritchHorror.MOD_ID)) {
					continue;
				}
				heard++;
				boolean screech = sound.location().getPath().equals("screech_far");
				double distance = new Vec3(packet.getX(), packet.getY(), packet.getZ()).distanceTo(player.getEyePosition());
				// The packet rounds positions, and more coarsely far from the middle of the world.
				helper.assertTrue(distance <= (screech ? c.falseSenses().falseScreechDistance()
				: c.falseSenses().falseSoundDistance()) + 1,
						sound.location() + " is too far away: " + distance);
				helper.assertTrue(distance < sound.getRange(packet.getVolume()),
						sound.location() + " cannot be heard from " + distance);
			}
			helper.assertValueEqual(heard, 100, "sounds heard");
		} finally {
			TestPlayers.leave(player);
		}
		helper.succeed();
	}

	@GameTest
	public void surroundingsChangeSanity(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.joinOnSurface(helper);
		try {
			atTime(helper, NOON, () -> {
				setSanity(player, 50);
				SanityTicker.tick(player);
				assertClose(helper, 50 + 0.6 / 60, sanity(player), "sanity by day");

				helper.setTime(MIDNIGHT);
				setSanity(player, 50);
				SanityTicker.tick(player);
				assertClose(helper, 50 - 1.5 / 60, sanity(player), "sanity by night");

				// Deep in the ground, the only place below sea level in the test world.
				BlockPos eyes = helper.absolutePos(BlockPos.ZERO).atY(helper.getLevel().getMinY());
				TestPlayers.moveTo(player, Vec3.atCenterOf(eyes).subtract(0, player.getEyeHeight(), 0));
				setSanity(player, 50);
				SanityTicker.tick(player);
				assertClose(helper, 50 - 1.0 / 60, sanity(player), "sanity in the dark underground");

				// The same spot at the bottom of open water is outdoors.
				for (BlockPos pos : BlockPos.betweenClosed(eyes, helper.absolutePos(new BlockPos(0, -3, 0)))) {
					helper.getLevel().setBlock(pos, Blocks.WATER.defaultBlockState(),
							Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
				}
				setSanity(player, 50);
				SanityTicker.tick(player);
				assertClose(helper, 50 - 1.5 / 60, sanity(player), "sanity under open water by night");
			});
		} finally {
			TestPlayers.leave(player);
		}
		helper.succeed();
	}

	@GameTest
	public void seeingAHorrorDrainsUntilItIsGone(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.joinOnSurface(helper);
		try {
			atTime(helper, MIDNIGHT, () -> {
				setSanity(player, 50);
				SanityTicker.markSeeingHorror(player);
				SanityTicker.tick(player);
				assertClose(helper, 50 - 7.5 / 60, sanity(player), "sanity when seeing a horror");
				setSanity(player, 50);
				SanityTicker.tick(player);
				assertClose(helper, 50 - 1.5 / 60, sanity(player), "sanity once it is out of sight");
			});
		} finally {
			TestPlayers.leave(player);
		}
		helper.succeed();
	}

	@GameTest
	public void nothingHappensToTheDeadOrToSpectators(GameTestHelper helper) {
		HorrorConfig c = EldritchHorror.config();
		ServerPlayer player = TestPlayers.joinOnSurface(helper);
		try {
			atTime(helper, MIDNIGHT, () -> {
				takeModSounds(player);
				player.setGameMode(GameType.SPECTATOR);
				assertUntouched(helper, player, c.falseSenses().falseScreechMaxSeconds(), "a spectator");
				player.setGameMode(GameType.SURVIVAL);
				player.setHealth(0);
				assertUntouched(helper, player, c.falseSenses().falseScreechMaxSeconds(), "a dead player");
				player.setHealth(player.getMaxHealth());
				SanityTicker.tick(player);
				helper.assertTrue(sanity(player) < 10, "the night should tell on them once they are back");
			});
		} finally {
			TestPlayers.leave(player);
		}
		helper.succeed();
	}

	private static void assertUntouched(GameTestHelper helper, ServerPlayer player, int seconds, String who) {
		setSanity(player, 10);
		SanityTicker.markSeeingHorror(player);
		for (int i = 0; i < seconds; i++) {
			SanityTicker.tick(player);
		}
		helper.assertValueEqual(sanity(player), 10.0, "sanity of " + who);
		helper.assertValueEqual(takeModSounds(player), List.of(), "sounds heard by " + who);
	}

	@GameTest
	public void omenDroneIsPrivate(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.joinOnSurface(helper);
		ServerPlayer other = TestPlayers.joinOnSurface(helper);
		try {
			atTime(helper, MIDNIGHT, () -> Omens.begin(player, 2));
			helper.assertValueEqual(takeModSounds(player), List.of("omen_drone"), "sounds at the start of an omen night");
			helper.assertValueEqual(takeModSounds(other), List.of(), "sounds heard by the other player");
		} finally {
			TestPlayers.leave(player);
			TestPlayers.leave(other);
		}
		helper.succeed();
	}

	/** Sanity changes by itself, driven by the server's own ticks. */
	@GameTest(maxTicks = 60)
	public void serverAppliesSanity(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.joinOnSurface(helper);
		TestPlayers.leaveBeforeTimeout(helper, player);
		setSanity(player, 50);
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(sanity(player) != 50, "sanity should change outdoors"))
				.thenExecute(() -> TestPlayers.leave(player))
				.thenSucceed();
	}
}
