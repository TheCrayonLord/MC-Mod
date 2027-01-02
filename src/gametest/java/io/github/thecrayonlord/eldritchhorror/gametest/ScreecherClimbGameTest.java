package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.ScreecherScene.FEET;
import static io.github.thecrayonlord.eldritchhorror.gametest.ScreecherScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.ScreecherScene.WIDE;

import io.github.thecrayonlord.eldritchhorror.core.ScreecherPosture;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** How the screecher climbs to a player whom it cannot reach on foot, and what keeps it down. */
public class ScreecherClimbGameTest {
	private static final int X = 16;
	private static final int Z = 12;

	/** A pillar one block thick, with the player on top of it. */
	private static ScreecherScene pillar(GameTestHelper helper, int height) {
		ScreecherScene scene = new ScreecherScene(helper, new Vec3(X + 0.5, FEET + height, Z + 0.5));
		scene.fill(X, FEET, Z, X, FEET + height - 1, Z, Blocks.COBBLESTONE);
		return scene;
	}

	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 700)
	public void climbsAPillar(GameTestHelper helper) {
		ScreecherScene scene = pillar(helper, 30);
		scene.hunt(4.5, Z + 0.5);
		scene.untilItStrikes()
				.thenExecute(() -> helper.assertTrue(scene.screecher().isClimbing(), "it should strike as it climbs"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	/** They stand with their middle past the edge, so that there is only air right under it. */
	private static void climbsToTheEdge(GameTestHelper helper, double x, double z) {
		ScreecherScene scene = pillar(helper, 12);
		TestPlayers.moveTo(scene.player(), helper.absoluteVec(new Vec3(x, FEET + 12, z)));
		scene.hunt(4.5, Z + 0.5);
		scene.untilItStrikes()
				.thenExecute(() -> helper.assertTrue(scene.hasClimbed(), "it should have climbed"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 500)
	public void climbsToAPlayerAtTheNearEdge(GameTestHelper helper) {
		climbsToTheEdge(helper, X - 0.2, Z + 0.5);
	}

	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 500)
	public void climbsToAPlayerAtTheSideEdge(GameTestHelper helper) {
		climbsToTheEdge(helper, X + 0.5, Z - 0.2);
	}

	/** Nine blocks wide, so that they are out of its reach from outside. */
	private static void getsOverARing(GameTestHelper helper, Block block) {
		ScreecherScene scene = new ScreecherScene(helper, new Vec3(X - 0.5, FEET, Z + 0.5));
		for (int i = -5; i <= 5; i++) {
			for (int side : new int[] {-5, 5}) {
				scene.connected(X - 1 + i, FEET, Z + side, block);
				scene.connected(X - 1 + side, FEET, Z + i, block);
			}
		}
		scene.hunt(4.5, Z + 0.5);
		scene.untilItStrikes()
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 500)
	public void getsOverAFence(GameTestHelper helper) {
		getsOverARing(helper, Blocks.OAK_FENCE);
	}

	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 500)
	public void getsOverACobblestoneWall(GameTestHelper helper) {
		getsOverARing(helper, Blocks.COBBLESTONE_WALL);
	}

	/** It comes to the foot of the wall bent low, and a block is put where its head would be as it rises. */
	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 700)
	public void doesNotRiseIntoABlockAtTheFoot(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, new Vec3(20.5, FEET + 12, Z + 0.5));
		scene.fill(6, FEET, 0, 23, FEET + 11, 23, Blocks.STONE);
		scene.fill(6, FEET, Z, 15, FEET + 1, Z, Blocks.AIR);
		// The shaft is wide enough for it to stand in.
		scene.fill(14, FEET, Z - 1, 15, FEET + 11, Z + 1, Blocks.AIR);
		// The outside of the block is shut to it, so that it must go in.
		scene.fill(5, FEET + 2, 0, 5, FEET + 2, 23, Blocks.STONE);
		scene.hunt(3.5, Z + 0.5);
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(scene.screecher().isClimbing(), "it should climb"))
				.thenExecute(() -> scene.fill(15, FEET + 3, Z - 1, 15, FEET + 3, Z + 1, Blocks.STONE))
				.thenExecuteFor(60, () -> helper.assertTrue(scene.place().y < FEET + 0.5, "it should stay down"))
				.thenExecute(() -> scene.fill(15, FEET + 3, Z - 1, 15, FEET + 3, Z + 1, Blocks.AIR))
				.thenWaitUntil(() -> helper.assertTrue(scene.hasStruck(), "it should climb after all"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	/** The pillar is taken away beside it, but for the piece that the player stands on. */
	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 500)
	public void fallsWhenTheWallIsGone(GameTestHelper helper) {
		ScreecherScene scene = pillar(helper, 30);
		scene.hunt(4.5, Z + 0.5);
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(scene.place().y > FEET + 6, "it should climb"))
				.thenExecute(() -> scene.fill(X, FEET, Z, X, FEET + 27, Z, Blocks.AIR))
				.thenExecuteAfter(40, () -> helper.assertTrue(scene.screecher().onGround() && !scene.screecher().isClimbing()
						&& scene.place().y < FEET + 0.1, "it should have fallen: " + scene.place()))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	/** The top of the wall juts out, so that a hole halfway up, two blocks deep, is the only ledge there is. */
	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 900)
	public void givesUpANookThatLeadsNowhere(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, new Vec3(20.5, FEET + 14, Z + 0.5));
		scene.fill(12, FEET, 0, 23, FEET + 13, 23, Blocks.STONE);
		scene.fill(10, FEET + 13, 0, 11, FEET + 13, 23, Blocks.STONE);
		scene.fill(12, FEET + 5, Z, 13, FEET + 5, Z, Blocks.AIR);
		scene.hunt(4.5, Z + 0.5);
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(scene.place().x > 12 && scene.place().y > FEET + 4, "it should be in the nook"))
				.thenWaitUntil(() -> helper.assertTrue(scene.screecher().onGround() && scene.place().y < FEET + 0.1,
						"it should come down again"))
				.thenExecuteFor(300, () -> helper.assertValueEqual(scene.climbs(), 1, "climbs"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	/** They get from one pillar to another, which is on its own side of the first. */
	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 700)
	public void turnsBackForAPlayerWhoMovedAway(GameTestHelper helper) {
		ScreecherScene scene = pillar(helper, 20);
		scene.fill(4, FEET, Z, 4, FEET + 19, Z, Blocks.COBBLESTONE);
		scene.hunt(10.5, Z + 0.5);
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(scene.place().y > FEET + 3, "it should climb"))
				.thenExecute(() -> TestPlayers.moveTo(scene.player(), helper.absoluteVec(new Vec3(4.5, FEET + 20, Z + 0.5))))
				.thenExecuteAfter(30, () -> helper.assertTrue(scene.place().y < FEET + 0.1, "it should have let go: " + scene.place()))
				.thenWaitUntil(() -> helper.assertTrue(scene.hasStruck(), "it should climb to them there"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	/** Running about on top does not shake it off the wall. */
	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 400)
	public void keepsClimbingToAPlayerWhoRunsAboutAbove(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, new Vec3(20.5, FEET + 20, 9.5));
		scene.fill(12, FEET, 0, 23, FEET + 19, 23, Blocks.STONE);
		scene.hunt(4.5, Z + 0.5);
		int[] ticks = new int[1];
		helper.onEachTick(() -> {
			if (scene.screecher().isClimbing() && !scene.hasStruck() && ticks[0]++ % 20 == 0) {
				TestPlayers.moveTo(scene.player(), helper.absoluteVec(new Vec3(20.5, FEET + 20, ticks[0] % 40 == 1 ? 15.5 : 9.5)));
			}
		});
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(scene.place().y >= FEET + 20, "it should get to the top: " + scene.place()))
				.thenExecute(() -> helper.assertValueEqual(scene.climbs(), 1, "climbs"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	/** One that never stoops climbs too, as it stands. */
	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 700)
	public void climbsUprightIfItNeverStoops(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, new Vec3(18.5, FEET + 12, Z + 0.5));
		scene.fill(12, FEET, 6, 23, FEET + 11, 18, Blocks.STONE);
		scene.hunt(4.5, Z + 0.5, "{\"screecherLowestGap\": 5}");
		scene.untilItStrikes()
				.thenExecute(() -> {
					helper.assertTrue(scene.hasClimbed(), "it should have climbed");
					helper.assertValueEqual(scene.posturesSeen(), Set.of(ScreecherPosture.STANDING), "postures on the way");
				})
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	/** Once over the edge it goes on, here down to the far side of a wall. */
	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 700)
	public void climbsIntoAWalledYard(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, new Vec3(18.5, FEET, Z + 0.5));
		scene.walls(10, 4, 22, 20, 7, Blocks.STONE_BRICKS);
		scene.hunt(4.5, Z + 0.5);
		scene.untilItStrikes()
				.thenExecute(() -> {
					helper.assertTrue(scene.hasClimbed(), "it should have climbed");
					helper.assertTrue(scene.place().x > 11, "it should be in the yard: " + scene.place());
				})
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	/** Terraces, each too high for a step, so that it has to climb three times. */
	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 900)
	public void climbsFromLedgeToLedge(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, new Vec3(20.5, FEET + 18, Z + 0.5));
		scene.fill(9, FEET, 0, 23, FEET + 5, 23, Blocks.STONE);
		scene.fill(12, FEET + 6, 0, 23, FEET + 11, 23, Blocks.STONE);
		scene.fill(15, FEET + 12, 0, 23, FEET + 17, 23, Blocks.STONE);
		// Or else it would get round over the rim of the test.
		scene.fill(9, FEET + 6, 0, 11, FEET + 11, 0, Blocks.STONE);
		scene.fill(9, FEET + 6, 23, 11, FEET + 11, 23, Blocks.STONE);
		scene.hunt(4.5, Z + 0.5);
		scene.untilItStrikes()
				.thenExecute(() -> helper.assertValueEqual(scene.climbs(), 3, "climbs"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 1000)
	public void waitsOutsideAClosedHouse(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, new Vec3(16.5, FEET, Z + 0.5));
		scene.walls(12, 8, 20, 16, 4, Blocks.OAK_PLANKS);
		scene.fill(12, FEET + 4, 8, 20, FEET + 4, 16, Blocks.OAK_PLANKS);
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertFalse(scene.isPlayerUnderOpenSky(), "the roof should keep out the sky"))
				.thenExecute(() -> scene.hunt(4.5, Z + 0.5))
				.thenExecuteFor(600, () -> {
					helper.assertFalse(scene.hasStruck(), "it should not reach the player");
					helper.assertTrue(scene.place().y < FEET + 1.5 && !scene.screecher().isClimbing(), "it should stay on the ground");
				})
				.thenExecute(() -> helper.assertTrue(scene.screecher().distanceTo(scene.player()) < 9, "it should wait close by"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	/** The player stands on a platform that juts out from the pillar on every side. */
	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 500)
	public void anOverhangStopsIt(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, new Vec3(X + 0.5, FEET + 13, Z + 0.5));
		scene.fill(X, FEET, Z, X, FEET + 11, Z, Blocks.COBBLESTONE);
		scene.fill(X - 2, FEET + 12, Z - 2, X + 2, FEET + 12, Z + 2, Blocks.COBBLESTONE);
		scene.hunt(4.5, Z + 0.5);
		scene.itNeverStrikesIn(400, () -> helper.assertTrue(scene.place().y < FEET + 8, "it should not get past the overhang"));
	}

	/** A player who builds a roof over it as it comes up sends it back down. */
	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 700)
	public void letsGoUnderANewOverhang(GameTestHelper helper) {
		ScreecherScene scene = pillar(helper, 30);
		scene.hunt(4.5, Z + 0.5);
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(scene.place().y > FEET + 5, "it should climb"))
				.thenExecute(() -> {
					int y = Mth.ceil(scene.place().y + scene.screecher().getBbHeight()) + 1;
					scene.fill(X - 2, y, Z - 2, X - 1, y, Z + 2, Blocks.COBBLESTONE);
				})
				.thenWaitUntil(() -> helper.assertTrue(scene.screecher().onGround() && scene.place().y < FEET + 0.1
						&& !scene.screecher().isClimbing(), "it should be back on the ground"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	/** Driven off halfway up, it drops and is gone in time. */
	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 700)
	public void letsGoWhenDrivenOff(GameTestHelper helper) {
		ScreecherScene scene = pillar(helper, 30);
		scene.hunt(4.5, Z + 0.5);
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(scene.place().y > FEET + 8, "it should climb"))
				.thenExecute(() -> scene.screecher().leave(true))
				.thenWaitUntil(() -> helper.assertTrue(scene.screecher().isRemoved() || !scene.screecher().isClimbing()
						&& scene.place().y < FEET + 0.1, "it should come down"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	/** Steps lead up to the player from one side. */
	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 500)
	public void doesNotClimbWhereItCanWalk(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, new Vec3(21.5, FEET + 6, Z + 0.5));
		scene.fill(12, FEET, 6, 23, FEET + 5, 20, Blocks.STONE);
		for (int step = 0; step < 6; step++) {
			scene.fill(step + 6, FEET, 17, step + 6, FEET + step, 20, Blocks.STONE);
		}
		scene.hunt(4.5, Z + 0.5);
		scene.untilItStrikes()
				.thenExecute(() -> helper.assertFalse(scene.hasClimbed(), "it should not have climbed"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	private static void staysDown(GameTestHelper helper, int climbHeight) {
		ScreecherScene scene = pillar(helper, 30);
		scene.hunt(4.5, Z + 0.5, "{\"screecherClimbHeight\": " + climbHeight + "}");
		scene.itNeverStrikesIn(300, () -> helper.assertTrue(!scene.screecher().isClimbing() && scene.place().y < FEET + 1.5,
				"it should stay on the ground"));
	}

	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 400)
	public void climbHeightOfZeroKeepsItDown(GameTestHelper helper) {
		staysDown(helper, 0);
	}

	@GameTest(environment = NIGHT, structure = WIDE, skyAccess = true, maxTicks = 400)
	public void climbsNoHigherThanItsLimit(GameTestHelper helper) {
		staysDown(helper, 29);
	}
}
