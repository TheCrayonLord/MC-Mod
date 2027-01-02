package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.ScreecherScene.FEET;
import static io.github.thecrayonlord.eldritchhorror.gametest.ScreecherScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.ScreecherScene.WIDE;

import io.github.thecrayonlord.eldritchhorror.core.DamageKind;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What the screecher does about fire and lava between it and its prey. That they hurt it is tested with the rest of it. */
public class ScreecherFireGameTest {
	private static final int X = 15;
	private static final int Z = 12;
	private static final Vec3 SPOT = new Vec3(X + 0.5, FEET, Z + 0.5);

	/** Puts this all round the player, from so many blocks away to so many, at this height. */
	private static void ring(ScreecherScene scene, int from, int to, int y, Block block) {
		for (BlockPos pos : BlockPos.betweenClosed(X - to, y, Z - to, X + to, y, Z + to)) {
			if (Math.max(Math.abs(pos.getX() - X), Math.abs(pos.getZ() - Z)) >= from) {
				scene.set(pos.getX(), pos.getY(), pos.getZ(), block);
			}
		}
	}

	private static double burns(ScreecherScene scene) {
		return scene.screecher().damageThisVisit().getOrDefault(DamageKind.FIRE, 0.0);
	}

	private static void getsThroughAndBurns(GameTestHelper helper, ScreecherScene scene) {
		scene.hunt(2.5, Z + 0.5);
		scene.untilItStrikes()
				.thenExecute(() -> helper.assertTrue(burns(scene) > 0, "it should have burnt"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 500)
	public void crossesARingOfFire(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, SPOT);
		ring(scene, 6, 7, FEET - 1, Blocks.NETHERRACK);
		ring(scene, 6, 7, FEET, Blocks.FIRE);
		getsThroughAndBurns(helper, scene);
	}

	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 500)
	public void crossesMagma(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, SPOT);
		ring(scene, 6, 8, FEET - 1, Blocks.MAGMA_BLOCK);
		getsThroughAndBurns(helper, scene);
	}

	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 700)
	public void wadesThroughALavaMoat(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, SPOT);
		ring(scene, 6, 7, FEET - 1, Blocks.LAVA);
		getsThroughAndBurns(helper, scene);
	}

	/** Too deep to stand in, and eight blocks across. It swims over and gets out on the far side. */
	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 1500)
	public void swimsADeepLakeOfLava(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, new Vec3(21.5, FEET, Z + 0.5));
		scene.fill(5, FEET - 7, 0, 14, FEET - 1, 23, Blocks.STONE);
		scene.fill(6, FEET - 6, 1, 13, FEET - 1, 22, Blocks.LAVA);
		// The sides are shut, so that there is no way round.
		scene.fill(6, FEET, 0, 13, 7, 0, Blocks.STONE);
		scene.fill(6, FEET, 23, 13, 7, 23, Blocks.STONE);
		getsThroughAndBurns(helper, scene);
	}

	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 500)
	public void staysOutOfLavaIfItShunsFire(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, SPOT);
		ring(scene, 6, 7, FEET - 1, Blocks.LAVA);
		scene.hunt(2.5, Z + 0.5, "{\"screecherShunsFire\": true}");
		scene.itNeverStrikesIn(300, () -> helper.assertValueEqual(burns(scene), 0.0, "burns"));
	}

	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 500)
	public void staysOutOfFireIfItShunsFire(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, SPOT);
		ring(scene, 6, 7, FEET - 1, Blocks.NETHERRACK);
		ring(scene, 6, 7, FEET, Blocks.FIRE);
		scene.hunt(2.5, Z + 0.5, "{\"screecherShunsFire\": true}");
		scene.itNeverStrikesIn(300, () -> helper.assertValueEqual(burns(scene), 0.0, "burns"));
	}

	/** A pool lies in the straight way to the player, with room to go round it. */
	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 500)
	public void goesRoundLavaThatIsNotInTheWay(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, new Vec3(21.5, FEET, Z + 0.5));
		scene.fill(8, FEET - 1, Z - 1, 11, FEET - 1, Z + 1, Blocks.LAVA);
		scene.hunt(2.5, Z + 0.5);
		scene.untilItStrikes()
				.thenExecute(() -> helper.assertValueEqual(burns(scene), 0.0, "burns"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	/** Crossing would bring it no nearer than the wall of a shut house, so it waits on dry ground. */
	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 600)
	public void doesNotWaitInLava(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, SPOT);
		scene.walls(X - 3, Z - 3, X + 3, Z + 3, 3, Blocks.STONE);
		scene.fill(X - 3, FEET + 3, Z - 3, X + 3, FEET + 3, Z + 3, Blocks.STONE);
		ring(scene, 4, 7, FEET - 1, Blocks.LAVA);
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertFalse(scene.isPlayerUnderOpenSky(), "the roof should keep out the sky"))
				.thenExecute(() -> scene.hunt(2.5, Z + 0.5))
				.thenExecuteFor(300, () -> helper.assertValueEqual(burns(scene), 0.0, "burns"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}
}
