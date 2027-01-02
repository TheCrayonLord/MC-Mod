package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.TICKS_PER_SECOND;
import static io.github.thecrayonlord.eldritchhorror.gametest.KrakenScene.SURFACE;

import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenEncounter;
import io.github.thecrayonlord.eldritchhorror.core.KrakenGrab.End;
import io.github.thecrayonlord.eldritchhorror.entity.DeepOneEntity;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.NightGauntEntity;
import io.github.thecrayonlord.eldritchhorror.world.DeepOneDirector;
import io.github.thecrayonlord.eldritchhorror.world.GauntDirector;
import io.github.thecrayonlord.eldritchhorror.world.KrakenAttack;
import io.github.thecrayonlord.eldritchhorror.world.KrakenDirector;
import io.github.thecrayonlord.eldritchhorror.world.SwimmerAttack;
import io.github.thecrayonlord.eldritchhorror.world.WardingFloats;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Tests of what becomes of one creature's doings when another has a part in them. */
public class CrossFeatureGameTest {
	private static final int TIMEOUT = 2000;
	/** How far the sea reaches from its middle, in blocks. Any carry is shorter. */
	private static final int SEA = 15;
	private static final HorrorConfig C = StrangerScene.configWith("""
			{"krakenMinDepth": 6, "gauntCarryMinDistance": 8, "gauntCarryMaxDistance": 8}""");

	/** Has Deep Ones come up in so small a sea. */
	private static final HorrorConfig NEAR = StrangerScene.configWith("{\"deepOneSpawnMinDistance\": 8}");

	/* A night-gaunt and the ocean */

	/** It may let go of them out there, and that buys them no peace: they are a swimmer like any other. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void oneWhomANightGauntDropsInDeepOceanIsFairGame(GameTestHelper helper) {
		KrakenScene.run(helper, SEA, SEA, 21, sea -> {
			carriedFromAnIslet(sea, 90);
			Vec3 off = sea.player.position().subtract(sea.scene.start);
			helper.assertTrue(Math.max(Math.abs(off.x), Math.abs(off.z)) < SEA, "they should be over the sea: " + off);
			helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), 0, "grace of the kraken as they are let go");
			sea.swim(sea.player, off.x, off.z);
			KrakenDirector.setTicksUntilTaken(sea.player, 1000);
			for (int i = 0; i < 100; i++) {
				KrakenDirector.tick(sea.player);
			}
			helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), 0, "grace of the kraken once they swim");
			helper.assertValueEqual(KrakenDirector.ticksUntilTaken(sea.player), 900, "the time until it takes them");
		});
	}

	/** It takes them out of the other's hold, and then that is over. It was not the kraken that they got the better of. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aNightGauntTakesASwimmerWhomTheKrakenHolds(GameTestHelper helper) {
		KrakenScene.run(helper, 21, sea -> {
			SwimmerAttack grab = sea.pull(C);
			sea.pass(5);
			sea.stop(sea.client);
			NightGauntEntity gaunt = ModEntities.NIGHT_GAUNT.create(sea.level, EntitySpawnReason.EVENT);
			gaunt.snapTo(sea.player.position().add(0, 2, 0));
			sea.level.addFreshEntity(gaunt);
			helper.assertTrue(sea.player.startRiding(gaunt, true, true), "it should take them");
			sea.tick();
			helper.assertValueEqual(grab.state().end(), End.SWIMMER_GONE, "how the hold ended");
			helper.assertTrue(sea.player.getVehicle() == gaunt, "the night-gaunt should have them");
			helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), 0, "grace of the kraken");
			double before = sea.player.getY();
			sea.pass(40);
			helper.assertTrue(sea.player.getY() > before + 5, "it should carry them up, from " + before + " to " + sea.player.getY());
			sea.assertNothingLeft("with the swimmer carried off");
		});
	}

	/** Although it had them in its grip with the other. Whoever is left in the boat is left alone as ever. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aRiderTakenByANightGauntEarnsNoGrace(GameTestHelper helper) {
		KrakenScene.run(helper, 21, sea -> {
			ServerPlayer other = sea.scene.join(sea.scene.start.add(0, 0, 1), 1);
			AbstractBoat boat = sea.boatWithPlayer();
			sea.board(other, boat);
			KrakenAttack attack = sea.riseToTheSurface(KrakenGameTest.C);
			helper.assertTrue(sea.passUntil(10, () -> attack.state().phase() == KrakenEncounter.Phase.GRIPPING), "it should grip");
			NightGauntEntity gaunt = ModEntities.NIGHT_GAUNT.create(sea.level, EntitySpawnReason.EVENT);
			gaunt.snapTo(other.position().add(0, 3, 0));
			sea.level.addFreshEntity(gaunt);
			helper.assertTrue(other.startRiding(gaunt, true, true), "it should take them");
			sea.pass(5);
			helper.assertFalse(attack.isOver(), "the kraken should go on with the other");
			// Dropped before the encounter is over, which makes no difference.
			other.stopRiding();
			gaunt.discard();
			helper.assertTrue(sea.passUntil(20, attack::isOver), "the boat should be crushed");
			helper.assertValueEqual(KrakenDirector.graceLeft(other), 0, "grace of the one who was taken");
			KrakenGameTest.assertGraceBegan(sea, sea.player);
			sea.assertNothingLeft("with one carried off");
		});
	}

	/* A warding float and the time of peace */

	/** It is not worn out while the kraken leaves them alone anyway, and is as good as ever after that. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aFloatIsSparedForAsLongAsItsRiderIs(GameTestHelper helper) {
		KrakenScene.run(helper, 21, sea -> {
			AbstractBoat boat = sea.boatWithPlayer();
			WardingFloats.hang(boat);
			KrakenDirector.setTicksUntilNext(sea.player, 1000);
			HorrorConfig brief = StrangerScene.configWith("{\"krakenGraceSeconds\": 2}");
			KrakenDirector.startGrace(sea.player, brief);
			int grace = KrakenDirector.graceLeft(sea.player);
			sea.pass(grace - 1);
			helper.assertValueEqual(WardingFloats.used(boat), 0, "what is used of it in the time of peace");
			sea.pass(21);
			int used = WardingFloats.used(boat);
			helper.assertTrue(used >= 19 && used <= 21, "what is used of it a second later: " + used);
			helper.assertValueEqual(KrakenDirector.ticksUntilNext(sea.player), 1000, "the time until the kraken comes");
		});
	}

	/* Deep Ones and the kraken */

	/** Something for Deep Ones to come ashore on, as they come for nobody whom they would only swim to. */
	private static void sandbank(KrakenScene sea) {
		sea.fill(7, SURFACE - 3, -5, 14, SURFACE, 5, Blocks.STONE);
	}

	/** Both come for the same player. The boat is crushed as it would be, and the raid goes on. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aRaidAndTheKrakenCanComeForOnePlayerAtOnce(GameTestHelper helper) {
		KrakenScene.run(helper, SEA, 2 * SEA, 21, sea -> {
			sandbank(sea);
			AbstractBoat boat = sea.boatWithPlayer();
			KrakenAttack attack = sea.riseToTheSurface(C);
			int came = DeepOneDirector.raid(sea.player, NEAR);
			helper.assertTrue(came > 0, "Deep Ones should come");
			helper.assertTrue(sea.passUntil(20, () -> {
				// Or the Deep Ones alone could be the end of them, and with that of the fight.
				sea.player.setHealth(sea.player.getMaxHealth());
				return attack.isOver();
			}), "the fight for the boat should end");
			helper.assertValueEqual(attack.state().end(), KrakenEncounter.End.CRUSHED, "how it ended");
			helper.assertTrue(boat.isRemoved(), "the boat should be gone");
			List<DeepOneEntity> raid = sea.entities(DeepOneEntity.class);
			helper.assertValueEqual(raid.size(), came, "Deep Ones still there");
			helper.assertTrue(raid.stream().allMatch(deepOne -> deepOne.getTarget() == sea.player), "and after the player");
			// Counted down where the level ticks its players, which a scene does not.
			sea.player.damageCooldownTime = 0;
			helper.assertTrue(sea.passUntil(20, () -> sea.player.getHealth() < sea.player.getMaxHealth()), "they should hurt them");
			raid.forEach(Entity::discard);
			sea.assertNothingLeft("with a raid on");
		});
	}

	/** Their blows do not tear a swimmer out of its hold. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aRaidFreesNobodyWhomTheKrakenHolds(GameTestHelper helper) {
		KrakenScene.run(helper, SEA, 2 * SEA, 21, sea -> {
			sandbank(sea);
			SwimmerAttack grab = sea.pull(C);
			helper.assertTrue(DeepOneDirector.raid(sea.player, NEAR) > 0, "Deep Ones should come");
			for (int i = 0; i < 60 * TICKS_PER_SECOND && sea.player.isAlive(); i++) {
				// As if they wore the best that there is, so that there is time for blows.
				if (i < 20 * TICKS_PER_SECOND) {
					sea.player.setHealth(sea.player.getMaxHealth());
				}
				sea.tick();
				helper.assertTrue(!grab.isOver() || !sea.player.isAlive(), "it should hold them, and ended with " + grab.state().end());
			}
			helper.assertFalse(sea.player.isAlive(), "they should die in the end");
			sea.pass(1);
			helper.assertTrue(sea.entities(DeepOneEntity.class).size() > 0, "the Deep Ones should be none the worse for it");
			sea.entities(DeepOneEntity.class).forEach(Entity::discard);
			sea.assertNothingLeft("with a raid on");
		});
	}

	/* Two in one boat */

	/** The days of peace after a kill are those of the killer alone. Whoever rides with others shares their fate. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void theQuietDaysOfOneDoNotCoverTheOtherInTheirBoat(GameTestHelper helper) {
		KrakenScene.run(helper, 21, sea -> {
			ServerPlayer other = sea.scene.join(sea.scene.start.add(0, 0, 1), 1);
			AbstractBoat boat = sea.boatWithPlayer();
			sea.board(other, boat);
			KrakenDirector.setQuiet(sea.player, 24000);
			for (ServerPlayer present : List.of(sea.player, other)) {
				KrakenDirector.setTicksUntilNext(present, 20);
			}
			helper.assertTrue(sea.passUntil(2, () -> !KrakenDirector.visits(sea.level).isEmpty()), "it should come for the other");
			helper.assertValueEqual(KrakenDirector.ticksUntilNext(sea.player), 20, "the time of the one who is left alone");
			helper.assertTrue(sea.passUntil(30, () -> boat.isRemoved()), "the boat should be crushed with both in it");
			helper.assertTrue(KrakenDirector.quietLeft(sea.player) > 0, "their days of peace should go on");
			sea.assertNothingLeft("with one left alone in the boat");
		});
	}

	/** Until it lets go of them by itself. The islet is gone by then. */
	private static void carriedFromAnIslet(KrakenScene sea, int seconds) {
		BlockPos islet = sea.at(0, SURFACE, 0);
		sea.scene.set(islet, Blocks.STONE);
		TestPlayers.moveTo(sea.player, sea.scene.start);
		NightGauntEntity gaunt = sea.scene.summonAndBeCarried(C);
		sea.scene.set(islet, Blocks.WATER);
		for (int i = 0; GauntDirector.isCarried(sea.player); i++) {
			sea.scene.tick();
			sea.helper.assertTrue(i < seconds * TICKS_PER_SECOND, "it should let go");
		}
		gaunt.discard();
	}
}
