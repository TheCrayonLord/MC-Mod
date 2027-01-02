package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.TICKS_PER_SECOND;
import static io.github.thecrayonlord.eldritchhorror.gametest.KrakenKillGameTest.cutAll;
import static io.github.thecrayonlord.eldritchhorror.gametest.KrakenKillGameTest.health;
import static io.github.thecrayonlord.eldritchhorror.gametest.KrakenKillGameTest.strike;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.gametest.KrakenKillGameTest.Hunt;
import io.github.thecrayonlord.eldritchhorror.gametest.KrakenKillGameTest.Kit;
import io.github.thecrayonlord.eldritchhorror.world.KrakenDirector;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Tests of the wounds that the kraken still has when it comes again. All of a scene happens in one tick of the server,
 * so the time of the game stands still and nothing heals unless a test sets that on.
 */
public class KrakenWoundsGameTest {
	private static final Logger LOGGER = LoggerFactory.getLogger(KrakenWoundsGameTest.class);
	private static final int TIMEOUT = 1200;
	private static final HorrorConfig DEFAULTS = EldritchHorror.config();
	private static final int FULL = DEFAULTS.krakenFight().health();
	private static final int DEEP = 21;
	private static final long DAY = 24000;

	/** Has it come for whoever is in the boat with the player, be struck once by each of these, and sent away. */
	private static void encounter(KrakenScene sea, HorrorConfig c, float blow, ServerPlayer... strikers) {
		sea.riseToTheSurface(c);
		cutAll(sea);
		for (ServerPlayer striker : strikers) {
			sea.helper.assertTrue(strike(sea, striker, blow), "the blow should tell");
		}
		KrakenDirector.end(sea.player);
		sea.pass(40);
	}

	private static void assertNext(KrakenScene sea, ServerPlayer p, int health, String when) {
		sea.helper.assertValueEqual(KrakenDirector.healthOfNext(p), new KrakenDirector.Health(health, FULL),
				"what it next comes with " + when);
	}

	private static void afterDays(KrakenScene sea, double days, Runnable body) {
		ServerLevelData data = (ServerLevelData) sea.level.getLevelData();
		long now = data.getGameTime();
		try {
			data.setGameTime(now + Math.round(days * DAY));
			body.run();
		} finally {
			data.setGameTime(now);
		}
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void theNextEncounterStartsWounded(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.boatWithPlayer();
			assertNext(sea, sea.player, FULL, "at first");
			encounter(sea, DEFAULTS, 200, sea.player);
			assertNext(sea, sea.player, FULL - 100, "after the first");
			String status = CommandGameTest.statusOfKraken(helper, sea.player.getPlainTextName());
			helper.assertTrue(status.contains((FULL - 100) + " of its " + FULL + " health"), "status: " + status);

			sea.rise(DEFAULTS);
			helper.assertValueEqual(health(sea), FULL - 100, "health with which it comes");
			KrakenDirector.end(sea.player);
			sea.pass(40);
			assertNext(sea, sea.player, FULL - 100, "after one in which it was not struck");
			encounter(sea, DEFAULTS, 10, sea.player);
			assertNext(sea, sea.player, FULL - 100, "after one light blow, which should not heal it");
			encounter(sea, DEFAULTS, 200, sea.player);
			assertNext(sea, sea.player, FULL - 150, "after another that hurt it");

			sea.player.stopRiding();
			sea.riseForSwimmer(DEFAULTS);
			helper.assertValueEqual(health(sea), FULL - 150, "health with which it comes for a swimmer");
		});
	}

	/** It comes with the worst wounds that any of them gave it, and each who strikes it is remembered for all its wounds. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void theLargestHarmOfThoseInTheBoatCounts(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			ServerPlayer helpful = sea.scene.join(sea.scene.start.add(0, 0, 12), 1);
			ServerPlayer idle = sea.scene.join(sea.scene.start.add(0, 0, 13), 1);
			encounter(sea, DEFAULTS, 100, sea.player, helpful);
			assertNext(sea, sea.player, FULL - 100, "for the first who struck it");
			assertNext(sea, helpful, FULL - 100, "for the other");
			assertNext(sea, idle, FULL, "for one who only looked on");
			encounter(sea, DEFAULTS, 100, sea.player);
			assertNext(sea, sea.player, FULL - 100, "once more");
			encounter(sea, DEFAULTS, 200, sea.player);
			assertNext(sea, sea.player, FULL - 150, "for the one who went on");
			assertNext(sea, helpful, FULL - 100, "for the one who did not");

			sea.player.stopRiding();
			sea.board(helpful, boat);
			sea.board(sea.player, boat);
			sea.rise(DEFAULTS);
			helper.assertValueEqual(health(sea), FULL - 150, "health with which it comes for both");
			KrakenDirector.end(sea.player);
			sea.pass(40);
			sea.player.stopRiding();
			helpful.stopRiding();
			sea.board(idle, boat);
			helper.assertTrue(KrakenDirector.rise(idle), "it should come for the third");
			helper.assertValueEqual(KrakenDirector.health(idle).orElseThrow().left(), FULL, "health for the third alone");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aFullHealAfterTheDays(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.boatWithPlayer();
			encounter(sea, StrangerScene.configWith("{\"krakenWoundKeepShare\": 1}"), FULL - 1, sea.player);
			assertNext(sea, sea.player, 1, "at once");
			afterDays(sea, 1, () -> assertNext(sea, sea.player, (int) Math.ceil(1 + FULL / 3.0), "a day later"));
			afterDays(sea, 2, () -> {
				assertNext(sea, sea.player, (int) Math.ceil(1 + 2 * FULL / 3.0), "two days later");
				sea.rise(DEFAULTS);
				helper.assertValueEqual(health(sea), (int) Math.ceil(1 + 2 * FULL / 3.0), "health with which it comes then");
				KrakenDirector.end(sea.player);
				sea.pass(40);
			});
			afterDays(sea, DEFAULTS.kraken().woundHealDays(), () -> {
				sea.rise(DEFAULTS);
				helper.assertValueEqual(health(sea), FULL, "health with which it comes after all the days");
				KrakenDirector.end(sea.player);
				sea.pass(40);
			});
			sea.rise(StrangerScene.configWith("{\"krakenWoundHealDays\": 0}"));
			helper.assertValueEqual(health(sea), FULL, "health if the settings have it heal at once");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aKillClearsIt(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.boatWithPlayer();
			ServerPlayer friend = sea.scene.join(sea.scene.start.add(0, 0, 12), 1);
			encounter(sea, DEFAULTS, 100, sea.player, friend);
			sea.riseToTheSurface(DEFAULTS);
			cutAll(sea);
			strike(sea, sea.player, 50);
			strike(sea, friend, FULL);
			sea.tick();
			helper.assertTrue(KrakenDirector.quietLeft(sea.player) > 0, "it should be dead");
			assertNext(sea, sea.player, FULL, "for one who struck it");
			assertNext(sea, friend, FULL, "for the one who killed it");
			sea.pass(200);
			sea.rise(DEFAULTS);
			helper.assertValueEqual(health(sea), FULL, "health of another");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void itLastsThroughDeathAndRelog(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.boatWithPlayer();
			sea.riseToTheSurface(DEFAULTS);
			cutAll(sea);
			strike(sea, sea.player, 200);
			// In the middle of the encounter, and as a server that stops would have them leave.
			TestPlayers.leave(sea.player);
			ServerPlayer back = TestPlayers.join(helper, sea.player.getGameProfile());
			try {
				assertNext(sea, back, FULL - 100, "after they left and came back");
				back.setHealth(0);
				back = sea.level.getServer().getPlayerList().respawn(back, false, Entity.RemovalReason.KILLED);
				assertNext(sea, back, FULL - 100, "after they died");
			} finally {
				TestPlayers.leave(back);
			}
		});
	}

	/** What was saved of a player before it had lasting wounds: all that is saved now but those. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void anOldSaveLoadsWithNone(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.boatWithPlayer();
			encounter(sea, DEFAULTS, 200, sea.player);
			KrakenDirector.setTicksUntilNext(sea.player, 1234);
			sea.player.stopRiding();
			TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, sea.level.registryAccess());
			sea.player.saveWithoutId(output);
			CompoundTag saved = output.buildResult();
			assertNext(sea, loaded(sea, saved), FULL - 100, "for one who is loaded as they were saved");
			helper.assertTrue(saved.getCompoundOrEmpty("fabric:attachments").remove("eldritchhorror:kraken_wounds") != null,
					"the wounds should be saved");
			ServerPlayer old = loaded(sea, saved);
			assertNext(sea, old, FULL, "for one from an older world");
			helper.assertValueEqual(KrakenDirector.ticksUntilNext(old), 1234, "what else was saved of them");
		});
	}

	private static ServerPlayer loaded(KrakenScene sea, CompoundTag saved) {
		ServerPlayer loaded = (ServerPlayer) sea.helper.makeMockServerPlayer(GameType.SURVIVAL);
		loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, sea.level.registryAccess(), saved));
		return loaded;
	}

	/* How many encounters it takes */

	/**
	 * Half of all its wounds last, so one after the other they come to no more than twice what one encounter does. In plain
	 * iron that is not enough, and with the time of peace in between, in which it heals, with no plain sword.
	 * Each bears its bites for as long as they can, then cuts the tentacle and strikes on, and is whole again for the next.
	 */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aLoneSwordNeedsSeveralEncounters(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			for (Kit kit : List.of(new Kit("iron sword, in iron", new ItemStack(Items.IRON_SWORD), KrakenKillGameTest.iron()),
					new Kit("iron sword, in netherite with Protection IV", new ItemStack(Items.IRON_SWORD),
							KrakenKillGameTest.netherite(sea, 4)),
					new Kit("diamond sword, in iron", new ItemStack(Items.DIAMOND_SWORD), KrakenKillGameTest.iron()),
					new Kit("diamond sword, in netherite with Protection IV", new ItemStack(Items.DIAMOND_SWORD),
							KrakenKillGameTest.netherite(sea, 4)))) {
				int inARow = encountersToKill(sea, kit, 0);
				helper.assertTrue(inARow > 1, "one encounter should not be enough with " + kit.name());
				helper.assertTrue(inARow <= 6 || kit.name().equals("iron sword, in iron"), "a few should be with " + kit.name());
				// As the game has it: after the time of peace, and as soon as it then can come for a swimmer.
				int wait = DEFAULTS.kraken().graceSeconds() + DEFAULTS.kraken().swimMinSeconds();
				LOGGER.info("Kraken killed by one with {} in {} encounters in a row, or {} with {} s in between ({}: never)",
						kit.name(), inARow, encountersToKill(sea, kit, wait), wait, MOST + 1);
			}
		});
	}

	private static final int MOST = 9;

	/** One more than the most that are tried if those are not enough. */
	private static int encountersToKill(KrakenScene sea, Kit kit, int secondsBetween) {
		ServerPlayer hunter = KrakenKillGameTest.armed(sea, kit, 12);
		ServerLevelData data = (ServerLevelData) sea.level.getLevelData();
		long now = data.getGameTime();
		int encounters = 0;
		try {
			for (Hunt hunt = null; (hunt == null || hunt.left() > 0) && encounters <= MOST; encounters++) {
				hunter.setHealth(hunter.getMaxHealth());
				hunt = KrakenKillGameTest.hunt(sea, kit, List.of(hunter), 8, 120);
				data.setGameTime(data.getGameTime() + (long) secondsBetween * TICKS_PER_SECOND);
			}
		} finally {
			data.setGameTime(now);
			TestPlayers.leave(hunter);
		}
		return encounters;
	}
}
