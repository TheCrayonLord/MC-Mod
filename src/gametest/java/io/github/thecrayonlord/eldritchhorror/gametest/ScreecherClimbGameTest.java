package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.ScreecherScene.FEET;
import static io.github.thecrayonlord.eldritchhorror.gametest.ScreecherScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.ScreecherScene.WIDE;

import io.github.thecrayonlord.eldritchhorror.core.ScreecherPosture;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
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
