package io.github.thecrayonlord.eldritchhorror.gametest;

import io.github.thecrayonlord.eldritchhorror.world.GauntDropPoint;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Tests of where a player may be dropped. Each builds a small floor in the air of its own area, which is open to
 * the sky so that nothing is above it, judges it at once and takes it away again.
 */
public class GauntDropPointGameTest {
	/* The height, within the test area, of the floor that each scene is built on. */
	private static final int FLOOR = 2;
	private static final BlockPos CENTER = new BlockPos(3, FLOOR, 3);
	/* How far above the floor an overhang is, and the height that a column is judged from, above all of a scene. */
	private static final int OVERHANG = 4;
	private static final int ABOVE = 5;

	@GameTest(skyAccess = true)
	public void grassIsSafe(GameTestHelper helper) {
		judge(helper, true, "grass", () -> floor(helper, Blocks.GRASS_BLOCK));
		judge(helper, true, "short grass", () -> {
			floor(helper, Blocks.GRASS_BLOCK);
			helper.setBlock(CENTER.above(), Blocks.SHORT_GRASS);
		});
		helper.succeed();
	}

	@GameTest(skyAccess = true)
	public void hazardsAreNotSafe(GameTestHelper helper) {
		judge(helper, false, "a lava pool", () -> pool(helper, Blocks.LAVA, 1));
		judge(helper, false, "a campfire", () -> onStone(helper, Blocks.CAMPFIRE));
		judge(helper, false, "a soul campfire", () -> onStone(helper, Blocks.SOUL_CAMPFIRE));
		judge(helper, false, "fire", () -> onStone(helper, Blocks.FIRE));
		judge(helper, false, "magma", () -> floor(helper, Blocks.MAGMA_BLOCK));
		judge(helper, false, "magma under shallow water", () -> {
			floor(helper, Blocks.MAGMA_BLOCK);
			helper.setBlock(CENTER.above(), Blocks.WATER);
		});
		judge(helper, false, "a cactus", () -> {
			floor(helper, Blocks.SAND);
			helper.setBlock(CENTER.above(), Blocks.CACTUS);
		});
		judge(helper, false, "a berry bush", () -> {
			floor(helper, Blocks.GRASS_BLOCK);
			helper.setBlock(CENTER.above(), Blocks.SWEET_BERRY_BUSH);
		});
		judge(helper, false, "powder snow", () -> onStone(helper, Blocks.POWDER_SNOW));
		for (Block spike : new Block[] {Blocks.POINTED_DRIPSTONE, Blocks.ICICLE, Blocks.SULFUR_SPIKE}) {
			judge(helper, false, spike.toString(), () -> onStone(helper, spike));
		}
		judge(helper, false, "a lava cauldron", () -> onStone(helper, Blocks.LAVA_CAULDRON));
		helper.succeed();
	}

	@GameTest(skyAccess = true)
	public void hazardsBesideTheLandingAreNotSafe(GameTestHelper helper) {
		for (BlockPos beside : new BlockPos[] {CENTER.east(), CENTER.above().west(), CENTER.above(2).north(),
				CENTER.above().south().east()}) {
			judge(helper, false, "magma at " + beside, () -> {
				floor(helper, Blocks.STONE);
				helper.setBlock(beside, Blocks.MAGMA_BLOCK);
			});
		}
		judge(helper, true, "magma two blocks away", () -> {
			floor(helper, Blocks.STONE);
			helper.setBlock(CENTER.above().east(2), Blocks.MAGMA_BLOCK);
		});
		helper.succeed();
	}

	@GameTest(skyAccess = true)
	public void anythingSolidToLandOnIsSafe(GameTestHelper helper) {
		judge(helper, true, "a tree canopy", () -> floor(helper, Blocks.OAK_LEAVES));
		judge(helper, true, "glass", () -> floor(helper, Blocks.GLASS));
		judge(helper, true, "a slab", () -> floor(helper, Blocks.STONE_SLAB));
		judge(helper, true, "a fence", () -> onStone(helper, Blocks.OAK_FENCE));
		judge(helper, false, "something in the way", () -> onStone(helper, Blocks.TORCH));
		judge(helper, false, "something in the way of their head", () -> {
			floor(helper, Blocks.STONE);
			helper.setBlock(CENTER.above(2), Blocks.TORCH);
		});
		helper.succeed();
	}

	/** A ladder at the side of its block catches nobody, so what is under it is what counts. */
	@GameTest(skyAccess = true)
	public void whatAFallWouldPassByDoesNotCount(GameTestHelper helper) {
		Runnable ladder = () -> {
			floor(helper, Blocks.MAGMA_BLOCK);
			helper.setBlock(CENTER.above(3).south(), Blocks.STONE);
			helper.setBlock(CENTER.above(3), Blocks.LADDER);
		};
		judge(helper, false, "magma under a ladder", ladder);
		assertGround(helper, helper.absolutePos(CENTER).getY() + 1, ladder);
		helper.succeed();
	}

	@GameTest(skyAccess = true)
	public void waterIsSafeWhenDeepOrOverAFloor(GameTestHelper helper) {
		judge(helper, true, "deep water", () -> pool(helper, Blocks.WATER, 2));
		judge(helper, true, "shallow water over stone", () -> pool(helper, Blocks.WATER, 1));
		judge(helper, false, "shallow water over nothing", () -> helper.setBlock(CENTER.above(), Blocks.WATER));
		helper.succeed();
	}

	/** Magma draws down whatever is in the water over it, however deep that is. */
	@GameTest(skyAccess = true)
	public void hazardsAtTheBottomOfWaterAreNotSafe(GameTestHelper helper) {
		for (int depth : new int[] {1, 2, 3}) {
			judge(helper, false, "magma under water " + depth + " deep", () -> {
				pool(helper, Blocks.WATER, depth);
				floor(helper, Blocks.MAGMA_BLOCK);
			});
		}
		helper.succeed();
	}

	/** A player near the edge of a block is caught by what is higher in the next column, or the one cornerwise. */
	@GameTest(skyAccess = true)
	public void whatTheEdgeOfTheirFeetWouldCatchOnCounts(GameTestHelper helper) {
		double floor = helper.absolutePos(CENTER).getY();
		BlockPos ledge = CENTER.above(OVERHANG);
		for (Vec3 off : new Vec3[] {new Vec3(0.4, 0, 0), new Vec3(-0.4, 0, 0), new Vec3(0, 0, 0.4),
				new Vec3(0, 0, -0.4), new Vec3(0.4, 0, 0.4)}) {
			BlockPos beside = ledge.offset((int) Math.signum(off.x), 0, (int) Math.signum(off.z));
			Vec3 point = point(helper).add(off);
			for (Block hazard : new Block[] {Blocks.MAGMA_BLOCK, Blocks.LAVA}) {
				judgeAt(helper, point, false, hazard + " next door, " + off, () -> {
					floor(helper, Blocks.GRASS_BLOCK);
					helper.setBlock(beside, hazard);
				});
			}
			judgeAt(helper, point, false, "a campfire on a ledge next door, " + off, () -> {
				floor(helper, Blocks.GRASS_BLOCK);
				helper.setBlock(beside.below(), Blocks.STONE);
				helper.setBlock(beside, Blocks.CAMPFIRE);
			});
			assertGroundAt(helper, point, floor + OVERHANG + 1, () -> {
				floor(helper, Blocks.GRASS_BLOCK);
				helper.setBlock(beside, Blocks.STONE);
			});
		}
		Runnable ledgeToTheEast = () -> {
			floor(helper, Blocks.GRASS_BLOCK);
			helper.setBlock(ledge.east(), Blocks.MAGMA_BLOCK);
		};
		Vec3 clearOfIt = point(helper).add(0.1, 0, 0);
		judgeAt(helper, clearOfIt, true, "magma that their feet miss", ledgeToTheEast);
		assertGroundAt(helper, clearOfIt, floor + 1, ledgeToTheEast);
		helper.succeed();
	}

	/** An overhang of magma over a stone floor: what is judged is the first thing under the height asked about. */
	@GameTest(skyAccess = true)
	public void judgesWhatIsBelowTheHeightGivenNotTheTopOfTheColumn(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Vec3 above = point(helper);
		Vec3 below = above.subtract(0, ABOVE - 2, 0);
		int floor = helper.absolutePos(CENTER).getY();
		floor(helper, Blocks.STONE);
		helper.setBlock(CENTER.above(OVERHANG), Blocks.MAGMA_BLOCK);
		boolean safeAbove = GauntDropPoint.isSafeBelow(level, above.x, above.y, above.z);
		boolean safeBelow = GauntDropPoint.isSafeBelow(level, below.x, below.y, below.z);
		double groundAbove = GauntDropPoint.groundHeight(level, above.x, above.y, above.z);
		double groundBelow = GauntDropPoint.groundHeight(level, below.x, below.y, below.z);
		clear(helper);
		helper.assertFalse(safeAbove, "from above, the overhang is what is landed on");
		helper.assertTrue(safeBelow, "from below it, the ground is");
		helper.assertTrue(groundAbove == floor + OVERHANG + 1, "ground from above: " + groundAbove);
		helper.assertTrue(groundBelow == floor + 1, "ground from below: " + groundBelow);
		helper.succeed();
	}

	/** The column is searched only down to the floor here, as the real bottom of the world is under the whole test. */
	@GameTest(skyAccess = true)
	public void nothingDownToTheBottomIsNotSafe(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Vec3 point = point(helper);
		int floor = helper.absolutePos(CENTER).getY();
		floor(helper, Blocks.STONE);
		boolean onTheFloor = GauntDropPoint.isSafeBelow(level, point.x, point.y, point.z, floor);
		boolean overNothing = GauntDropPoint.isSafeBelow(level, point.x, point.y, point.z, floor + 1);
		clear(helper);
		helper.assertTrue(onTheFloor, "a floor at the lowest height should count");
		helper.assertFalse(overNothing, "an empty column should not be safe");
		helper.succeed();
	}

	@GameTest
	public void unloadedLandIsNotSafeAndStaysUnloaded(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Vec3 far = point(helper).add(100_000, 0, 100_000);
		BlockPos spot = BlockPos.containing(far);
		helper.assertFalse(GauntDropPoint.isSafeBelow(level, far.x, far.y, far.z), "unloaded land should not be safe");
		helper.assertTrue(GauntDropPoint.groundHeight(level, far.x, far.y, far.z) == level.getMinY(), "no ground is known");
		helper.assertFalse(level.isLoaded(spot), "asking should not load it");
		helper.succeed();
	}

	/** One chunk of land with none loaded round it, and spots near each of its four sides. */
	@GameTest
	public void landNextToUnloadedLandIsNotSafeAndLoadsNothing(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ChunkPos chunk = ChunkPos.containing(BlockPos.containing(point(helper).add(200_000, 0, 200_000)));
		level.getChunk(chunk.x(), chunk.z());
		double x = chunk.getMinBlockX();
		double y = level.getHeight(Heightmap.Types.WORLD_SURFACE, chunk.getMinBlockX() + 8, chunk.getMinBlockZ() + 8) + 9;
		double z = chunk.getMinBlockZ();
		helper.assertTrue(GauntDropPoint.isSafeBelow(level, x + 8.5, y, z + 8.5), "the middle of the chunk should be safe");
		// The feet are over this chunk alone, but what could harm them reaches into the next.
		for (Vec3 spot : List.of(new Vec3(x + 14.8, y, z + 8.5), new Vec3(x + 1.2, y, z + 8.5),
				new Vec3(x + 8.5, y, z + 14.8), new Vec3(x + 8.5, y, z + 1.2))) {
			helper.assertFalse(GauntDropPoint.isSafeBelow(level, spot.x, spot.y, spot.z), "it should not be safe at " + spot);
			helper.assertTrue(GauntDropPoint.groundHeight(level, spot.x, spot.y, spot.z) == y - 9, "the ground at " + spot);
		}
		// Here the feet themselves reach into the next.
		for (Vec3 spot : List.of(new Vec3(x + 15.8, y, z + 8.5), new Vec3(x + 0.2, y, z + 8.5),
				new Vec3(x + 8.5, y, z + 15.8), new Vec3(x + 8.5, y, z + 0.2))) {
			helper.assertFalse(GauntDropPoint.isSafeBelow(level, spot.x, spot.y, spot.z), "it should not be safe at " + spot);
			helper.assertTrue(GauntDropPoint.groundHeight(level, spot.x, spot.y, spot.z) == level.getMinY(),
					"no ground should be known at " + spot);
		}
		ChunkPos.rangeClosed(chunk, 1).filter(other -> !other.equals(chunk)).forEach(other ->
				helper.assertFalse(level.hasChunk(other.x(), other.z()), "asking should not load " + other));
		helper.succeed();
	}

	@GameTest(skyAccess = true)
	public void groundHeightIsTheTopOfWhatAFallWouldMeet(GameTestHelper helper) {
		int floor = helper.absolutePos(CENTER).getY();
		assertGround(helper, floor + 1, () -> floor(helper, Blocks.STONE));
		assertGround(helper, floor + 1, () -> {
			floor(helper, Blocks.GRASS_BLOCK);
			helper.setBlock(CENTER.above(), Blocks.SHORT_GRASS);
		});
		assertGround(helper, floor + 0.5, () -> floor(helper, Blocks.STONE_SLAB));
		assertGround(helper, floor + 1 + 8 / 9.0, () -> pool(helper, Blocks.WATER, 1));
		helper.succeed();
	}

	private static void assertGround(GameTestHelper helper, double expected, Runnable build) {
		assertGroundAt(helper, point(helper), expected, build);
	}

	private static void assertGroundAt(GameTestHelper helper, Vec3 point, double expected, Runnable build) {
		build.run();
		double height = GauntDropPoint.groundHeight(helper.getLevel(), point.x, point.y, point.z);
		clear(helper);
		helper.assertTrue(Math.abs(height - expected) < 1e-4, "ground at " + height + ", not " + expected);
	}

	private static void judge(GameTestHelper helper, boolean safe, String what, Runnable build) {
		judgeAt(helper, point(helper), safe, what, build);
	}

	private static void judgeAt(GameTestHelper helper, Vec3 point, boolean safe, String what, Runnable build) {
		build.run();
		boolean judged = GauntDropPoint.isSafeBelow(helper.getLevel(), point.x, point.y, point.z);
		clear(helper);
		helper.assertTrue(judged == safe, what + " should " + (safe ? "" : "not ") + "be safe");
	}

	private static Vec3 point(GameTestHelper helper) {
		return Vec3.atCenterOf(helper.absolutePos(CENTER.above(ABOVE)));
	}

	/** A floor of this block, three by three, around the center. */
	private static void floor(GameTestHelper helper, Block block) {
		BlockPos.betweenClosed(CENTER.offset(-1, 0, -1), CENTER.offset(1, 0, 1))
				.forEach(pos -> helper.setBlock(pos, block));
	}

	private static void onStone(GameTestHelper helper, Block block) {
		floor(helper, Blocks.STONE);
		helper.setBlock(CENTER.above(), block);
	}

	/** A stone floor with this liquid on it, to this depth, walled in. */
	private static void pool(GameTestHelper helper, Block liquid, int depth) {
		floor(helper, Blocks.STONE);
		for (BlockPos pos : BlockPos.betweenClosed(CENTER.offset(-2, 1, -2), CENTER.offset(2, depth, 2))) {
			boolean wall = Math.abs(pos.getX() - CENTER.getX()) == 2 || Math.abs(pos.getZ() - CENTER.getZ()) == 2;
			helper.setBlock(pos, wall ? Blocks.STONE : liquid);
		}
	}

	private static void clear(GameTestHelper helper) {
		BlockPos.betweenClosed(CENTER.offset(-2, 0, -2), CENTER.offset(2, OVERHANG, 2))
				.forEach(pos -> helper.setBlock(pos, Blocks.AIR));
	}
}
