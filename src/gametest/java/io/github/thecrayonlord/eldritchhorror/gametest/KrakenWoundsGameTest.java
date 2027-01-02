package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.TICKS_PER_SECOND;
import static io.github.thecrayonlord.eldritchhorror.gametest.KrakenKillGameTest.cutAll;
import static io.github.thecrayonlord.eldritchhorror.gametest.KrakenKillGameTest.health;
import static io.github.thecrayonlord.eldritchhorror.gametest.KrakenKillGameTest.strike;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter;
import io.github.thecrayonlord.eldritchhorror.gametest.KrakenKillGameTest.Kit;
import io.github.thecrayonlord.eldritchhorror.world.KrakenAttack;
import io.github.thecrayonlord.eldritchhorror.world.KrakenDirector;
import java.util.List;
import java.util.OptionalInt;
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
			assertNext(sea, sea.player, FULL - 105, "after one light blow");
			encounter(sea, DEFAULTS, 200, sea.player);
			assertNext(sea, sea.player, FULL - 205, "after another that hurt it");

			sea.player.stopRiding();
			sea.riseForSwimmer(DEFAULTS);
			helper.assertValueEqual(health(sea), FULL - 205, "health with which it comes for a swimmer");
		});
	}

	/** It comes with the worst wounds that any of them gave it, and each is remembered for their own blows only. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void theLargestHarmOfThoseInTheBoatCounts(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			ServerPlayer helpful = sea.scene.join(sea.scene.start.add(0, 0, 12), 1);
			ServerPlayer idle = sea.scene.join(sea.scene.start.add(0, 0, 13), 1);
			encounter(sea, DEFAULTS, 100, sea.player, helpful);
			assertNext(sea, sea.player, FULL - 50, "for the first who struck it");
			assertNext(sea, helpful, FULL - 50, "for the other");
			assertNext(sea, idle, FULL, "for one who only looked on");
			encounter(sea, DEFAULTS, 100, sea.player);
			assertNext(sea, sea.player, FULL - 100, "once more");
			assertNext(sea, helpful, FULL - 50, "for the one who was not there");
			sea.riseToTheSurface(DEFAULTS);
			cutAll(sea);
			strike(sea, idle, 2);
			KrakenDirector.end(sea.player);
			sea.pass(40);
			assertNext(sea, idle, FULL - 1, "for one who only tapped it, wounded as it was");

			sea.player.stopRiding();
			sea.board(helpful, boat);
			sea.board(sea.player, boat);
			sea.rise(DEFAULTS);
			helper.assertValueEqual(health(sea), FULL - 100, "health with which it comes for both");
			KrakenDirector.end(sea.player);
			sea.pass(40);
			sea.player.stopRiding();
			helpful.stopRiding();
			sea.board(idle, boat);
			helper.assertTrue(KrakenDirector.rise(idle), "it should come for the third");
			helper.assertValueEqual(KrakenDirector.health(idle).orElseThrow().left(), FULL - 1, "health for the third alone");
		});
	}

	/** It is there for those who are in the boat as its tentacles rise. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void oneWhoBoardsInTheWarningBringsTheirWounds(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			ServerPlayer late = sea.scene.join(sea.scene.start.add(0, 0, 12), 1);
			encounter(sea, DEFAULTS, 200, late);
			KrakenAttack attack = sea.rise(DEFAULTS);
			sea.pass(20);
			helper.assertValueEqual(health(sea), FULL, "health in the warning");
			sea.board(late, boat);
			helper.assertTrue(sea.passUntil(10, () -> attack.state().phase() == KrakenEncounter.Phase.RISING), "it should rise");
			helper.assertValueEqual(health(sea), FULL - 100, "health as it rises");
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

	/** One who left before it died, whose wounds are with what was saved of them. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aKillClearsItForOneWhoHasLeft(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			sea.boatWithPlayer();
			ServerPlayer gone = sea.scene.join(sea.scene.start.add(0, 0, 12), 1);
			ServerPlayer other = sea.scene.join(sea.scene.start.add(0, 0, 13), 1);
			encounter(sea, DEFAULTS, 100, other);
			TestPlayers.leave(other);
			sea.riseToTheSurface(DEFAULTS);
			cutAll(sea);
			strike(sea, gone, 200);
			TestPlayers.leave(gone);
			strike(sea, sea.player, FULL);
			sea.tick();
			helper.assertTrue(KrakenDirector.quietLeft(sea.player) > 0, "it should be dead");
			sea.pass(200);
			ServerPlayer back = TestPlayers.join(helper, gone.getGameProfile());
			ServerPlayer otherBack = TestPlayers.join(helper, other.getGameProfile());
			try {
				assertNext(sea, back, FULL, "for one who struck it and left");
				assertNext(sea, otherBack, FULL - 50, "for one who had no part in it");
				KrakenDirector.setQuiet(sea.player, 0);
				encounter(sea, DEFAULTS, 100, back);
				TestPlayers.leave(back);
				back = TestPlayers.join(helper, gone.getGameProfile());
				assertNext(sea, back, FULL - 50, "for the same one, after another encounter");
			} finally {
				TestPlayers.leave(back);
				TestPlayers.leave(otherBack);
			}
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
	 * Each bears its bites for as long as they can, then cuts the tentacle and strikes on, and is whole, fed and newly armed
	 * again for the next. Half of what each encounter does lasts, so back to back a few are enough for anyone. In the time
	 * of peace it heals about as much as that half: in plain iron nobody gets ahead of that, and only with both a better
	 * sword and the best armour does it take less than ten.
	 */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aLoneSwordNeedsSeveralEncounters(GameTestHelper helper) {
		KrakenScene.run(helper, DEEP, sea -> {
			ItemStack iron = new ItemStack(Items.IRON_SWORD);
			ItemStack diamond = new ItemStack(Items.DIAMOND_SWORD);
			List<ItemStack> best = KrakenKillGameTest.netherite(sea, 4);
			assertNeverInPlay(sea, new Kit("iron sword, in iron", iron, KrakenKillGameTest.iron()));
			assertNeeded(sea, new Kit("iron sword, in netherite with Protection IV", iron, best), 10, 25);
			assertNeeded(sea, new Kit("diamond sword, in iron", diamond, KrakenKillGameTest.iron()), 10, 30);
			assertNeeded(sea, new Kit("diamond sword, in netherite with Protection IV", diamond, best), 4, 9);
		});
	}

	private static void assertNeverInPlay(KrakenScene sea, Kit kit) {
		OptionalInt inPlay = encountersInPlay(sea, kit);
		sea.helper.assertTrue(inPlay.isEmpty(), "it should heal faster than it is hurt by " + kit.name() + ", not " + inPlay);
	}

	private static void assertNeeded(KrakenScene sea, Kit kit, int least, int most) {
		OptionalInt inPlay = encountersInPlay(sea, kit);
		sea.helper.assertTrue(inPlay.isPresent() && inPlay.getAsInt() >= least && inPlay.getAsInt() <= most,
				"with the time of peace in between it should take " + least + " to " + most + " with " + kit.name() + ", not "
						+ inPlay);
	}

	/**
	 * How many it takes as the game has it: after the time of peace, and as soon as it then can come for a swimmer. Without
	 * any time in between it takes few, whatever they have.
	 */
	private static OptionalInt encountersInPlay(KrakenScene sea, Kit kit) {
		OptionalInt inARow = encountersToKill(sea, kit, 0);
		sea.helper.assertTrue(inARow.isPresent() && inARow.getAsInt() >= 2 && inARow.getAsInt() <= 5,
				"one after the other it should take a few with " + kit.name() + ", not " + inARow);
		OptionalInt inPlay = encountersToKill(sea, kit, DEFAULTS.kraken().graceSeconds() + DEFAULTS.kraken().swimMinSeconds());
		LOGGER.info("Kraken killed by one with {}: encounters in a row {}, with the time of peace in between {}", kit.name(),
				inARow, inPlay);
		return inPlay;
	}

	/** Empty if it comes no weaker than the last time, and so never would be killed. */
	private static OptionalInt encountersToKill(KrakenScene sea, Kit kit, int secondsBetween) {
		ServerPlayer hunter = KrakenKillGameTest.armed(sea, kit, 12);
		ServerLevelData data = (ServerLevelData) sea.level.getLevelData();
		long now = data.getGameTime();
		try {
			int comesWith = Integer.MAX_VALUE;
			for (int encounters = 1; KrakenDirector.healthOfNext(hunter).left() < comesWith; encounters++) {
				comesWith = KrakenDirector.healthOfNext(hunter).left();
				hunter.setHealth(hunter.getMaxHealth());
				hunter.getFoodData().setFoodLevel(20);
				hunter.getFoodData().setSaturation(5);
				kit.give(hunter);
				if (KrakenKillGameTest.hunt(sea, kit, List.of(hunter), 8, 120).left() == 0) {
					return OptionalInt.of(encounters);
				}
				data.setGameTime(data.getGameTime() + (long) secondsBetween * TICKS_PER_SECOND);
			}
			return OptionalInt.empty();
		} finally {
			data.setGameTime(now);
			TestPlayers.leave(hunter);
		}
	}
}
