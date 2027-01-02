package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.TICKS_PER_SECOND;
import static io.github.thecrayonlord.eldritchhorror.gametest.KrakenScene.SURFACE;

import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.KrakenGrab.End;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.NightGauntEntity;
import io.github.thecrayonlord.eldritchhorror.world.GauntDirector;
import io.github.thecrayonlord.eldritchhorror.world.KrakenDirector;
import io.github.thecrayonlord.eldritchhorror.world.SwimmerAttack;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Tests of what becomes of one creature's doings when another has a part in them. */
public class CrossFeatureGameTest {
	private static final int TIMEOUT = 2000;
	/** How far the sea reaches from its middle, in blocks. Any carry is shorter, and may go on for longer. */
	private static final int SEA = 15;
	private static final HorrorConfig C = StrangerScene.configWith("""
			{"krakenMinDepth": 6, "gauntCarryMinDistance": 8, "gauntCarryMaxDistance": 8, "gauntCarryTurnBackFactor": 4,
			"gauntGraceSeconds": 0, "krakenGraceSeconds": 60}""");

	/* A night-gaunt and the ocean */

	/** From an islet, over the sea, to the land round it. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aNightGauntSetsNobodyDownOnDeepOcean(GameTestHelper helper) {
		KrakenScene.run(helper, SEA, SEA, 8, sea -> {
			for (int i = 0; i < 3; i++) {
				carriedFromAnIslet(sea, 90);
				Vec3 off = sea.player.position().subtract(sea.scene.start);
				helper.assertTrue(Math.max(Math.abs(off.x), Math.abs(off.z)) > SEA, "they should be over land: " + off);
				helper.assertValueEqual(KrakenDirector.graceLeft(sea.player), 0, "grace of the kraken");
				sea.player.setHealth(sea.player.getMaxHealth());
			}
		});
	}

	/** With nowhere else to go within reach. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aNightGauntThatHasTurnedBackMayAndThenTheKrakenSparesThem(GameTestHelper helper) {
		KrakenScene.run(helper, SEA, SEA, 8, sea -> {
			BlockPos ground = BlockPos.containing(sea.scene.start).below();
			BlockPos.betweenClosedStream(ground.offset(-60, 0, -60), ground.offset(60, 0, 60)).map(BlockPos::immutable)
					.filter(pos -> Math.max(Math.abs(pos.getX() - ground.getX()), Math.abs(pos.getZ() - ground.getZ())) > SEA)
					.forEach(pos -> sea.scene.set(pos, Blocks.MAGMA_BLOCK));
			double farthest = carriedFromAnIslet(sea, 120);
			helper.assertTrue(farthest > SEA, "it should look for land first, as far as " + farthest);
			Vec3 off = sea.player.position().subtract(sea.scene.start);
			helper.assertTrue(Math.max(Math.abs(off.x), Math.abs(off.z)) < SEA, "they should be over the sea: " + off);
			helper.assertTrue(KrakenDirector.graceLeft(sea.player) > (C.krakenGraceSeconds() - 1) * TICKS_PER_SECOND,
					"grace of the kraken: " + KrakenDirector.graceLeft(sea.player));
		});
	}

	/** They come back on land if there is any near, and else with the kraken's grace. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void oneWhoLeavesTheGameOverTheOceanIsNotLeftToTheKraken(GameTestHelper helper) {
		KrakenScene.run(helper, SEA, SEA, 21, sea -> {
			assertComesBack(sea, new Vec3(SEA - 4, 9, 0), false);
			BlockPos ground = BlockPos.containing(sea.scene.start).below();
			BlockPos.betweenClosedStream(ground.offset(-40, 0, -40), ground.offset(40, 0, 40)).map(BlockPos::immutable)
					.filter(pos -> Math.max(Math.abs(pos.getX() - ground.getX()), Math.abs(pos.getZ() - ground.getZ())) > SEA)
					.forEach(pos -> sea.scene.set(pos, Blocks.MAGMA_BLOCK));
			assertComesBack(sea, new Vec3(0, 9, 0), true);
		});
	}

	private static void assertComesBack(KrakenScene sea, Vec3 from, boolean atSea) {
		ServerPlayer player = sea.scene.join(sea.scene.start.add(from), 1);
		NightGauntEntity gaunt = ModEntities.NIGHT_GAUNT.create(sea.level, EntitySpawnReason.EVENT);
		gaunt.snapTo(player.position().add(0, 2, 0));
		sea.level.addFreshEntity(gaunt);
		player.startRiding(gaunt, true, true);
		TestPlayers.leave(player);
		ServerPlayer back = TestPlayers.join(sea.helper, player.getGameProfile());
		try {
			Vec3 off = back.position().subtract(sea.scene.start);
			sea.helper.assertTrue(off.horizontalDistance() < 40, "they should be near there: " + off);
			sea.helper.assertValueEqual(Math.max(Math.abs(off.x), Math.abs(off.z)) < SEA, atSea, "whether they are at sea, at " + off);
			sea.helper.assertValueEqual(KrakenDirector.graceLeft(back) > 0, atSea, "whether the kraken spares them");
		} finally {
			TestPlayers.leave(back);
			gaunt.discard();
		}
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

	/** Until it lets go of them by itself. The islet is gone by then. Returns how far off they were at the most. */
	private static double carriedFromAnIslet(KrakenScene sea, int seconds) {
		BlockPos islet = sea.at(0, SURFACE, 0);
		sea.scene.set(islet, Blocks.STONE);
		TestPlayers.moveTo(sea.player, sea.scene.start);
		NightGauntEntity gaunt = sea.scene.summonAndBeCarried(C);
		sea.scene.set(islet, Blocks.WATER);
		double farthest = 0;
		for (int i = 0; GauntDirector.isCarried(sea.player); i++) {
			sea.scene.tick();
			farthest = Math.max(farthest, sea.player.position().subtract(sea.scene.start).horizontalDistance());
			sea.helper.assertTrue(i < seconds * TICKS_PER_SECOND, "it should let go");
		}
		gaunt.discard();
		return farthest;
	}
}
