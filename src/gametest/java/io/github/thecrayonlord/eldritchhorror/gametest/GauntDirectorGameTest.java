package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.TICKS_PER_SECOND;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.entity.NightGauntEntity;
import io.github.thecrayonlord.eldritchhorror.world.GauntDirector;
import io.github.thecrayonlord.eldritchhorror.world.ScreecherDirector;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Tests of when night-gaunts come, how many, and for whom. */
public class GauntDirectorGameTest {
	private static final int TIMEOUT = 2000;

	/** Makes the player's next night-gaunts due, and lets one tick pass for their countdown. */
	private static void fallDue(ServerPlayer player) {
		GauntDirector.setTicksUntilNext(player, 1);
		GauntDirector.tick(player);
	}

	private static void assertDrawn(GameTestHelper helper, ServerPlayer player) {
		HorrorConfig c = EldritchHorror.config();
		int ticks = GauntDirector.ticksUntilNext(player);
		helper.assertTrue(ticks >= c.gaunt().minSeconds() * TICKS_PER_SECOND
				&& ticks <= c.gaunt().maxSeconds() * TICKS_PER_SECOND,
				"ticks until the next: " + ticks);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void oneComesWhenItIsDue(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			GauntScene.setStage(scene.player, EldritchHorror.config().gaunt().fromStage());
			GauntDirector.setTicksUntilNext(scene.player, 3);
			GauntDirector.tick(scene.player);
			GauntDirector.tick(scene.player);
			helper.assertValueEqual(scene.gaunts().size(), 0, "night-gaunts before it is due");
			GauntDirector.tick(scene.player);
			helper.assertValueEqual(scene.gaunts().size(), 1, "night-gaunts once it is due");
			assertDrawn(helper, scene.player);
			helper.assertTrue(scene.passUntil(30, () -> GauntDirector.isCarried(scene.player)), "it should be after them");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void countdownStandsStillWhileNoneCouldTakeThem(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			ServerPlayer player = scene.player;
			assertRuns(scene, true, "on a night in the open");
			helper.setTime(GauntScene.DAWN);
			assertRuns(scene, false, "by day");
			helper.setTime(15000);
			player.setGameMode(GameType.CREATIVE);
			assertRuns(scene, false, "in creative");
			player.setGameMode(GameType.SPECTATOR);
			assertRuns(scene, false, "as a spectator");
			player.setGameMode(GameType.SURVIVAL);
			GauntScene.setStage(player, EldritchHorror.config().gaunt().fromStage() - 1);
			assertRuns(scene, false, "at too low a stage");
			GauntScene.setStage(player, EldritchHorror.config().gaunt().fromStage());
			assertRuns(scene, true, "at the first stage at which they come");
			player.startFallFlying();
			assertRuns(scene, false, "while gliding");
			player.stopFallFlying();
			TestPlayers.moveTo(player, scene.start.subtract(0, 3, 0));
			assertRuns(scene, false, "under the ground");
			TestPlayers.moveTo(player, scene.start);
			scene.summonAndBeCarried(EldritchHorror.config());
			assertRuns(scene, false, "while carried");
			player.setHealth(0);
			assertRuns(scene, false, "when dead");
		});
	}

	private static void assertRuns(GauntScene scene, boolean runs, String when) {
		GauntDirector.setTicksUntilNext(scene.player, 100);
		GauntDirector.tick(scene.player);
		scene.helper.assertValueEqual(GauntDirector.ticksUntilNext(scene.player), runs ? 99 : 100, "ticks left " + when);
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void newcomerBesideAVeteranIsSafe(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			GauntScene.setStage(scene.player, 5);
			ServerPlayer newcomer = scene.join(scene.start.add(5, 0, 0), 2);
			fallDue(scene.player);
			fallDue(newcomer);
			helper.assertValueEqual(scene.gaunts().size(), 0, "night-gaunts that came by themselves");

			scene.summon();
			scene.pass(20 * TICKS_PER_SECOND);
			helper.assertFalse(GauntDirector.isCarried(scene.player) || GauntDirector.isCarried(newcomer),
					"it should take neither of them");

			TestPlayers.moveTo(newcomer, scene.start.add(EldritchHorror.config().nights().groupRadius() + 20, 0, 0));
			helper.assertTrue(scene.passUntil(30, () -> GauntDirector.isCarried(scene.player)),
					"alone, the veteran should be taken");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void pairsFromStageFive(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			GauntScene.setStage(scene.player, 4);
			fallDue(scene.player);
			helper.assertValueEqual(scene.gaunts().size(), 1, "night-gaunts at stage 4");
			scene.gaunts().forEach(Entity::discard);
			GauntScene.setStage(scene.player, 5);
			fallDue(scene.player);
			helper.assertValueEqual(scene.gaunts().size(), 2, "night-gaunts at stage 5");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void neverMoreThanTheCap(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			int most = EldritchHorror.config().gaunt().maxNearPlayer();
			scene.summon();
			for (int i = 0; i < 4; i++) {
				fallDue(scene.player);
				helper.assertTrue(scene.gaunts().size() <= most, "night-gaunts about: " + scene.gaunts().size());
			}
			helper.assertValueEqual(scene.gaunts().size(), most, "night-gaunts about in the end");
			assertDrawn(helper, scene.player);
		});
	}

	/** Only how far off it is over the land tells if one counts towards the cap. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void oneHighAboveCountsTowardsTheCap(GameTestHelper helper) {
		HorrorConfig c = StrangerScene.configWith("{\"gauntMaxNearPlayer\": 1, \"gauntCapRadius\": 16}");
		GauntScene.run(helper, scene -> {
			NightGauntEntity gaunt = scene.summon();
			gaunt.setPos(scene.start.add(0, 60, 15));
			GauntDirector.setTicksUntilNext(scene.player, 1);
			GauntDirector.tick(scene.player, c);
			helper.assertValueEqual(scene.gaunts().size(), 1, "night-gaunts while one is overhead");
			gaunt.setPos(scene.start.add(0, 0, 17));
			GauntDirector.setTicksUntilNext(scene.player, 1);
			GauntDirector.tick(scene.player, c);
			helper.assertValueEqual(scene.gaunts().size(), 2, "night-gaunts when that one is farther off");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void notTheScreechersQuarry(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			helper.assertValueEqual(ScreecherDirector.startVisit(scene.level.getServer(), scene.player),
					ScreecherDirector.Start.STARTED, "the visit");
			fallDue(scene.player);
			helper.assertValueEqual(scene.gaunts().size(), 0, "night-gaunts that came by themselves");
			scene.summon();
			scene.pass(15 * TICKS_PER_SECOND);
			helper.assertFalse(GauntDirector.isCarried(scene.player), "the screecher's quarry should be left to it");
			ScreecherDirector.dismiss(scene.level.getServer());
			helper.assertTrue(scene.passUntil(30, () -> GauntDirector.isCarried(scene.player)), "until the visit is over");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void comesFromOutOfView(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			for (int i = 0; i < 20; i++) {
				NightGauntEntity gaunt = scene.summon();
				Vec3 toIt = gaunt.position().subtract(scene.player.getEyePosition());
				helper.assertTrue(scene.player.getViewVector(1).dot(toIt) <= 0, "it should appear behind them");
				gaunt.discard();
			}
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void countdownSurvivesDeathAndRelog(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			GauntDirector.setTicksUntilNext(scene.player, 12345);
			scene.player.setHealth(0);
			ServerPlayer respawned = scene.level.getServer().getPlayerList()
					.respawn(scene.player, false, Entity.RemovalReason.KILLED);
			helper.assertValueEqual(GauntDirector.ticksUntilNext(respawned), 12345, "ticks left after death");
			TestPlayers.leave(respawned);
			ServerPlayer rejoined = TestPlayers.join(helper, scene.player.getGameProfile());
			helper.assertValueEqual(GauntDirector.ticksUntilNext(rejoined), 12345, "ticks left after logging in again");
		});
	}

	/** As for anyone whose world was saved before there were night-gaunts. */
	@GameTest
	public void playerWithoutACountdownDrawsOne(GameTestHelper helper) {
		// Not on the server's player list, so nothing has given them one.
		ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
		assertDrawn(helper, player);
		helper.assertValueEqual(GauntDirector.ticksUntilNext(player), GauntDirector.ticksUntilNext(player),
				"ticks left when asked again");
		helper.succeed();
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void commandSummonsOne(GameTestHelper helper) {
		GauntScene.run(helper, scene -> {
			String command = "eldritch gaunt summon " + scene.player.getGameProfile().name();
			helper.assertValueEqual(CommandGameTest.run(helper, command), "commands.eldritchhorror.gaunt.summoned", "reply");
			helper.assertValueEqual(scene.gaunts().size(), 1, "night-gaunts about");
			helper.setTime(GauntScene.DAWN);
			helper.assertValueEqual(CommandGameTest.run(helper, command), "commands.eldritchhorror.gaunt.not_now",
					"reply by day");
			helper.assertValueEqual(scene.gaunts().size(), 1, "night-gaunts about by day");
		});
	}
}
