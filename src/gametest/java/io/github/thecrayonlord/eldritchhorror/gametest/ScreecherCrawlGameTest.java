package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.ScreecherScene.FEET;
import static io.github.thecrayonlord.eldritchhorror.gametest.ScreecherScene.FIELD;
import static io.github.thecrayonlord.eldritchhorror.gametest.ScreecherScene.FIELD_SIZE;
import static io.github.thecrayonlord.eldritchhorror.gametest.ScreecherScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.ScreecherScene.SIZE;
import static io.github.thecrayonlord.eldritchhorror.gametest.ScreecherScene.WIDE;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherPosture;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import java.util.Collections;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/** How the screecher gets into places that are too low for it to stand in, and that it stays out of closed ones. */
public class ScreecherCrawlGameTest {
	/** A wall five blocks thick stands between them, from one side of the test to the other and up to its ceiling. */
	private static final int WALL = 10;
	private static final int WALL_END = 14;
	private static final int TOP = 7;
	private static final int MIDDLE = 12;
	private static final Vec3 BEYOND = new Vec3(20.5, FEET, MIDDLE + 0.5);

	private static ScreecherScene wall(GameTestHelper helper, int thickness) {
		ScreecherScene scene = new ScreecherScene(helper, BEYOND);
		scene.fill(WALL, FEET, 0, WALL + thickness - 1, TOP, SIZE - 1, Blocks.STONE);
		return scene;
	}

	/** The thick wall with a tunnel through it, one block wide and this high. */
	private static ScreecherScene tunnel(GameTestHelper helper, int height) {
		ScreecherScene scene = wall(helper, WALL_END - WALL + 1);
		scene.fill(WALL, FEET, MIDDLE, WALL_END, FEET + height - 1, MIDDLE, Blocks.AIR);
		return scene;
	}

	private static void door(ScreecherScene scene, int z, boolean open) {
		BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST)
				.setValue(DoorBlock.OPEN, open);
		scene.set(WALL, FEET, z, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		scene.set(WALL, FEET + 1, z, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
	}

	/** It gets to the player through the tunnel, bending this low and no lower, and then stands again. */
	private static void getsThrough(GameTestHelper helper, ScreecherScene scene, ScreecherPosture low) {
		scene.hunt(4.5, MIDDLE + 0.5);
		scene.untilItStrikes()
				.thenExecute(() -> helper.assertValueEqual(Collections.max(scene.posturesSeen()), low, "lowest posture on the way"))
				.thenWaitUntil(() -> helper.assertTrue(scene.screecher().posture() == ScreecherPosture.STANDING
						&& scene.place().x > WALL_END + 1, "it should stand again beyond the wall"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 400)
	public void crawlsThroughAOneHighTunnel(GameTestHelper helper) {
		getsThrough(helper, tunnel(helper, 1), ScreecherPosture.CRAWLING);
	}

	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 400)
	public void stoopsThroughADoorway(GameTestHelper helper) {
		getsThrough(helper, tunnel(helper, 2), ScreecherPosture.STOOPED);
	}

	/** The open door takes up three pixels of the doorway. */
	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 400)
	public void passesADoorLeftOpen(GameTestHelper helper) {
		ScreecherScene scene = wall(helper, 1);
		door(scene, MIDDLE, true);
		getsThrough(helper, scene, ScreecherPosture.STOOPED);
	}

	/** The tunnel turns twice. */
	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 600)
	public void crawlsRoundCorners(GameTestHelper helper) {
		ScreecherScene scene = wall(helper, WALL_END - WALL + 1);
		scene.fill(WALL, FEET, MIDDLE, WALL + 2, FEET, MIDDLE, Blocks.AIR);
		scene.fill(WALL + 2, FEET, MIDDLE, WALL + 2, FEET, MIDDLE + 3, Blocks.AIR);
		scene.fill(WALL + 2, FEET, MIDDLE + 3, WALL_END, FEET, MIDDLE + 3, Blocks.AIR);
		getsThrough(helper, scene, ScreecherPosture.CRAWLING);
	}

	/** The player is in a chamber three blocks high. */
	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 500)
	public void doesNotStandUpUnderACeiling(GameTestHelper helper) {
		ScreecherScene scene = tunnel(helper, 1);
		scene.fill(WALL_END + 1, FEET + 3, 0, SIZE - 1, TOP, SIZE - 1, Blocks.STONE);
		scene.hunt(4.5, MIDDLE + 0.5);
		scene.untilItStrikes()
				.thenWaitUntil(() -> helper.assertTrue(scene.place().x > WALL_END + 1.5, "it should come out of the tunnel"))
				.thenExecuteAfter(5, () -> { })
				.thenExecuteFor(40, () -> helper.assertValueEqual(scene.screecher().posture(), ScreecherPosture.STOOPED,
						"posture under the ceiling"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 400)
	public void aClosedDoorAndAWallStillStopIt(GameTestHelper helper) {
		ScreecherScene scene = wall(helper, 1);
		door(scene, MIDDLE, false);
		scene.fill(WALL, FEET, MIDDLE + 4, WALL, FEET + 1, MIDDLE + 4, Blocks.GLASS);
		scene.fill(WALL, FEET, MIDDLE - 4, WALL, FEET + 1, MIDDLE - 4, Blocks.GLASS_PANE);
		// Right behind it, the player would be in reach of a strike.
		TestPlayers.moveTo(scene.player(), helper.absoluteVec(new Vec3(WALL + 2.5, FEET, MIDDLE + 0.5)));
		scene.hunt(4.5, MIDDLE + 0.5);
		scene.itNeverStrikesIn(300, () -> helper.assertTrue(scene.place().x < WALL, "it should stay outside"));
	}

	/** The open way is a good four blocks longer. */
	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 400)
	public void walksRoundRatherThanCrawling(GameTestHelper helper) {
		ScreecherScene scene = tunnel(helper, 1);
		scene.fill(WALL, FEET, MIDDLE + 5, WALL_END, TOP, MIDDLE + 6, Blocks.AIR);
		scene.hunt(4.5, MIDDLE + 0.5);
		scene.untilItStrikes()
				.thenExecute(() -> helper.assertValueEqual(scene.posturesSeen(), Set.of(ScreecherPosture.STANDING),
						"postures on the way"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	/** Blocks are put before it, behind it and on both sides while it crawls, each time clear of its body. */
	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 1200)
	public void neverStuckWhenTheGapCloses(GameTestHelper helper) {
		ScreecherScene scene = tunnel(helper, 1);
		scene.hunt(4.5, MIDDLE + 0.5);
		int[] ahead = new int[1];
		int[] behind = new int[1];
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(scene.place().x > WALL + 1.2, "it should be in the tunnel"))
				.thenExecute(() -> {
					ahead[0] = Mth.floor(scene.place().x + 0.35) + 1;
					scene.set(ahead[0], FEET, MIDDLE, Blocks.STONE);
				})
				.thenExecuteFor(60, () -> assertCrawling(helper, scene, WALL - 9, ahead[0]))
				.thenExecute(() -> scene.set(ahead[0], FEET, MIDDLE, Blocks.AIR))
				.thenWaitUntil(() -> helper.assertTrue(scene.place().x > WALL + 2.2, "it should go on"))
				.thenExecute(() -> {
					behind[0] = Mth.floor(scene.place().x - 0.35) - 1;
					scene.set(behind[0], FEET, MIDDLE, Blocks.STONE);
					ahead[0] = Mth.floor(scene.place().x + 0.35) + 1;
					scene.set(ahead[0], FEET, MIDDLE, Blocks.STONE);
				})
				.thenExecuteFor(60, () -> {
					assertCrawling(helper, scene, behind[0], ahead[0]);
					helper.assertValueEqual(scene.screecher().posture(), ScreecherPosture.CRAWLING, "posture when shut in");
				})
				.thenExecute(() -> scene.set(ahead[0], FEET, MIDDLE, Blocks.AIR))
				.thenWaitUntil(() -> helper.assertTrue(scene.hasStruck(), "it should go on to the player"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	private static void assertCrawling(GameTestHelper helper, ScreecherScene scene, int from, int to) {
		helper.assertTrue(scene.place().x > from && scene.place().x < to, "it should be kept in: " + scene.place());
	}

	/** A passage one block high through open land into a shut room, which the player is in. */
	private static ScreecherScene passage(GameTestHelper helper, int length) {
		int room = 8 + length;
		ScreecherScene scene = new ScreecherScene(helper, new Vec3(room + 3.5, FEET, 24.5), FIELD_SIZE);
		scene.fill(8, FEET, 23, room - 1, FEET + 2, 25, Blocks.STONE);
		scene.fill(8, FEET, 24, room - 1, FEET, 24, Blocks.AIR);
		scene.walls(room, 21, room + 6, 27, 3, Blocks.STONE);
		scene.fill(room, FEET + 3, 21, room + 6, FEET + 3, 27, Blocks.STONE);
		scene.set(room, FEET, 24, Blocks.AIR);
		return scene;
	}

	private static void followsPassage(GameTestHelper helper, int length, double x) {
		ScreecherScene scene = passage(helper, length);
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertFalse(scene.isPlayerUnderOpenSky(), "the roof should keep out the sky"))
				.thenExecute(() -> scene.hunt(x, 30.5))
				.thenWaitUntil(() -> helper.assertTrue(scene.hasStruck(), "it should strike the player; it is "
						+ scene.screecher().posture() + " at " + scene.place()))
				.thenExecute(() -> helper.assertTrue(scene.place().x > length + 5, "it should have come through the passage"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	@GameTest(environment = NIGHT, structure = FIELD, maxTicks = 700)
	public void followsAPassageOfTwelveBlocks(GameTestHelper helper) {
		followsPassage(helper, 12, 4.5);
	}

	/** It comes up beside the room, and has to go all the way back to where the passage begins. */
	@GameTest(environment = NIGHT, structure = FIELD, maxTicks = 900)
	public void findsTheFarEndOfAPassageOfTwelveBlocks(GameTestHelper helper) {
		followsPassage(helper, 12, 23.5);
	}

	@GameTest(environment = NIGHT, structure = FIELD, maxTicks = 1200)
	public void findsTheFarEndOfAPassageOfTwentyFourBlocks(GameTestHelper helper) {
		followsPassage(helper, 24, 35.5);
	}

	@GameTest(environment = NIGHT, structure = FIELD, maxTicks = 900)
	public void followsAPassageOfTwentyFourBlocks(GameTestHelper helper) {
		followsPassage(helper, 24, 4.5);
	}

	/**
	 * They shuffle to and fro in the room, and it does not plan the whole way anew each time. Farther in, a short search
	 * finds them, and that it may repeat.
	 */
	@GameTest(environment = NIGHT, structure = FIELD, maxTicks = 900)
	public void keepsToALongWayWhileItLeadsToThem(GameTestHelper helper) {
		ScreecherScene scene = passage(helper, 24);
		Set<Path> ways = Collections.newSetFromMap(new IdentityHashMap<>());
		int[] ticks = new int[1];
		helper.onEachTick(() -> {
			if (scene.screecher() == null || scene.hasStruck() || scene.place().x < 10 || scene.place().x > 16) {
				return;
			}
			if (ticks[0]++ % 10 == 0) {
				TestPlayers.moveTo(scene.player(), helper.absoluteVec(new Vec3(35.5, FEET, ticks[0] % 20 == 1 ? 25.5 : 24.5)));
			}
			if (scene.screecher().getNavigation().getPath() != null) {
				ways.add(scene.screecher().getNavigation().getPath());
			}
		});
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertFalse(scene.isPlayerUnderOpenSky(), "the roof should keep out the sky"))
				.thenExecute(() -> scene.hunt(4.5, 30.5))
				.thenWaitUntil(() -> helper.assertTrue(scene.hasStruck(), "it should strike the player"))
				.thenExecute(() -> helper.assertTrue(ticks[0] > 30 && ways.size() <= 1, ways.size() + " ways in " + ticks[0] + " ticks"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	/** They go from one end of a shut box to the other, each with a slit to reach in by. */
	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 500)
	public void turnsToTheOpeningThatTheyAreAtNow(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, new Vec3(3.5, FEET, 16.5));
		scene.fill(2, FEET, 15, 21, FEET + 2, 17, Blocks.STONE);
		scene.fill(3, FEET, 16, 20, FEET + 1, 16, Blocks.AIR);
		scene.set(3, FEET + 1, 15, Blocks.STONE_SLAB);
		scene.set(20, FEET + 1, 15, Blocks.STONE_SLAB);
		scene.hunt(12.5, 3.5);
		Supplier<Path> way = () -> scene.screecher().getNavigation().getPath();
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(way.get() != null && way.get().canReach() && !scene.hasStruck(),
						"it should be on its way to the first slit"))
				.thenExecute(() -> TestPlayers.moveTo(scene.player(), helper.absoluteVec(new Vec3(20.5, FEET, 16.5))))
				.thenExecuteAfter(18, () -> helper.assertTrue(way.get() != null && way.get().getTarget().closerToCenterThan(
						scene.player().position(), 8), "it should be on its way to the second"))
				.thenWaitUntil(() -> helper.assertTrue(scene.hasStruck(), "it should strike the player"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	/** One block, shut in this way, fills the only gap in the wall. */
	private static void keepsOut(GameTestHelper helper, BlockState shut) {
		ScreecherScene scene = wall(helper, 1);
		scene.set(WALL, FEET, MIDDLE, shut);
		scene.hunt(4.5, MIDDLE + 0.5);
		scene.itNeverComesInFor(300, WALL);
	}

	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 400)
	public void aClosedTrapdoorStopsIt(GameTestHelper helper) {
		keepsOut(helper, Blocks.OAK_TRAPDOOR.defaultBlockState());
	}

	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 400)
	public void aClosedFenceGateStopsIt(GameTestHelper helper) {
		keepsOut(helper, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.EAST));
	}

	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 400)
	public void ironBarsStopIt(GameTestHelper helper) {
		keepsOut(helper, Blocks.IRON_BARS.defaultBlockState().setValue(IronBarsBlock.NORTH, true)
				.setValue(IronBarsBlock.SOUTH, true));
	}

	/** Driven off in there, with the way shut before it and behind it, it is gone in time. */
	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 800)
	public void leavesFromInsideATunnel(GameTestHelper helper) {
		ScreecherScene scene = tunnel(helper, 1);
		scene.hunt(4.5, MIDDLE + 0.5);
		int leaveTicks = EldritchHorror.config().screecher().leaveSeconds() * 20;
		helper.startSequence()
				.thenWaitUntil(() -> helper.assertTrue(scene.place().x > WALL + 2.2, "it should be in the tunnel"))
				.thenExecute(() -> {
					scene.set(Mth.floor(scene.place().x + 0.35) + 1, FEET, MIDDLE, Blocks.STONE);
					scene.set(Mth.floor(scene.place().x - 0.35) - 1, FEET, MIDDLE, Blocks.STONE);
					scene.screecher().leave(true);
				})
				.thenExecuteAfter(leaveTicks + 5, () -> helper.assertTrue(scene.screecher().isRemoved(), "it should be gone"))
				.thenExecute(scene::finish)
				.thenSucceed();
	}

	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 400)
	public void lowestGapOfFiveKeepsItOut(GameTestHelper helper) {
		ScreecherScene scene = tunnel(helper, 2);
		scene.hunt(4.5, MIDDLE + 0.5, "{\"screecherLowestGap\": 5}");
		scene.itNeverStrikesIn(300, () -> {
			helper.assertTrue(scene.place().x < WALL, "it should stay outside");
			helper.assertValueEqual(scene.screecher().posture(), ScreecherPosture.STANDING, "posture");
		});
	}

	@GameTest(environment = NIGHT, structure = WIDE, maxTicks = 400)
	public void lowestGapOfTwoKeepsItFromCrawling(GameTestHelper helper) {
		ScreecherScene scene = tunnel(helper, 1);
		scene.hunt(4.5, MIDDLE + 0.5, "{\"screecherLowestGap\": 2}");
		scene.itNeverStrikesIn(300, () -> {
			helper.assertTrue(scene.place().x < WALL, "it should stay outside");
			helper.assertFalse(scene.screecher().posture() == ScreecherPosture.CRAWLING, "it should not crawl");
		});
	}

	@GameTest(environment = NIGHT, structure = WIDE)
	public void isSlowerAndSmallerLowDown(GameTestHelper helper) {
		ScreecherScene scene = new ScreecherScene(helper, BEYOND);
		scene.hunt(4.5, MIDDLE + 0.5);
		ScreecherEntity screecher = scene.screecher();
		Vec3 from = screecher.position();
		Map<ScreecherPosture, Double> speeds = new EnumMap<>(ScreecherPosture.class);
		for (ScreecherPosture posture : ScreecherPosture.values()) {
			screecher.setPosture(posture);
			helper.assertValueEqual(screecher.getBbWidth(), (float) posture.width(), "width " + posture);
			helper.assertValueEqual(screecher.getBbHeight(), (float) posture.height(), "height " + posture);
			helper.assertValueEqual(screecher.getEyeHeight(), (float) posture.eyeHeight(), "height of its eyes " + posture);
			speeds.put(posture, distanceWalked(screecher, from));
			if (posture.isLow()) {
				helper.assertTrue(screecher.getEntityData().getNonDefaultValues().stream()
						.anyMatch(value -> value.value().equals(posture.ordinal())), "clients should be told");
			}
		}
		double standing = speeds.remove(ScreecherPosture.STANDING);
		speeds.forEach((posture, speed) -> helper.assertTrue(
				Math.abs(speed / standing - EldritchHorror.config().screecher().crawlSpeed()) < 0.02,
				"speed " + posture + " as a share of its own: " + speed / standing));
		scene.finish();
		helper.succeed();
	}

	private static double distanceWalked(ScreecherEntity screecher, Vec3 from) {
		screecher.setPos(from);
		screecher.setDeltaMovement(Vec3.ZERO);
		screecher.setOnGround(true);
		for (int i = 0; i < 20; i++) {
			screecher.setSpeed((float) screecher.getAttributeValue(Attributes.MOVEMENT_SPEED));
			screecher.travel(new Vec3(0, 0, screecher.zza));
		}
		return screecher.position().subtract(from).horizontalDistance();
	}
}
