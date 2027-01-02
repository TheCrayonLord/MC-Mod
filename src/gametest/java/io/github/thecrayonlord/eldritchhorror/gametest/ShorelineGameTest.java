package io.github.thecrayonlord.eldritchhorror.gametest;

import static io.github.thecrayonlord.eldritchhorror.gametest.DeepOneScene.GROUND;
import static io.github.thecrayonlord.eldritchhorror.gametest.GauntScene.NIGHT;
import static io.github.thecrayonlord.eldritchhorror.gametest.StrangerScene.configWith;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.world.Shoreline;
import java.util.Optional;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Tests of what water counts as a coast or riverbank, and of where Deep Ones come ashore. */
public class ShorelineGameTest {
	private static final int TIMEOUT = 2000;
	private static final HorrorConfig CONFIG = EldritchHorror.config();

	private static void assertShore(DeepOneScene scene, BlockPos water, boolean expected, String what) {
		assertShore(scene, water, CONFIG, expected, what);
	}

	private static void assertShore(DeepOneScene scene, BlockPos water, HorrorConfig c, boolean expected, String what) {
		scene.helper.assertTrue(Shoreline.isShoreWater(scene.level, water, c) == expected,
				what + " should " + (expected ? "" : "not ") + "count");
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aWideDeepPoolCounts(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.pool(0, 10, 19, 19, 2);
			for (BlockPos water : new BlockPos[] {scene.at(0, GROUND, 10), scene.at(4, GROUND, 14), scene.at(19, GROUND, 19)}) {
				assertShore(scene, water, true, "every part of 200 blocks of water");
			}
			assertShore(scene, scene.at(4, GROUND - 1, 14), false, "what is under the surface");
			assertShore(scene, scene.at(4, GROUND + 1, 14), false, "the air over it");
			assertShore(scene, scene.at(-1, GROUND, 14), false, "the bank");
			scene.scene.set(scene.at(0, GROUND, 10), Blocks.STONE);
			assertShore(scene, scene.at(4, GROUND, 14), false, "199 blocks of water");
		});
	}

	/** A river that winds, so that what is connected has to be followed. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aNarrowRiverCounts(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			HorrorConfig enough = configWith("{\"deepOneMinWaterSize\": 64}");
			scene.pool(0, 10, 29, 10, 2);
			scene.pool(0, 14, 29, 14, 2);
			assertShore(scene, scene.at(0, GROUND, 10), enough, false, "one reach of 30 blocks");
			scene.fill(29, GROUND - 1, 11, 29, GROUND, 13, Blocks.WATER);
			assertShore(scene, scene.at(0, GROUND, 10), enough, false, "two reaches and the bend, 63 blocks");
			scene.fill(0, GROUND, 15, 0, GROUND, 15, Blocks.WATER);
			assertShore(scene, scene.at(0, GROUND, 10), enough, true, "64 blocks in all");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void gardenWaterDoesNotCount(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.pool(0, 10, 2, 12, 3);
			assertShore(scene, scene.at(1, GROUND, 11), false, "a pond 3 by 3");
			scene.pool(10, 10, 10, 10, 3);
			assertShore(scene, scene.at(10, GROUND, 10), false, "a well");
			scene.pool(-20, 10, -5, 25, 1);
			assertShore(scene, scene.at(-10, GROUND, 15), false, "a wide puddle one block deep");
			scene.helper.assertFalse(Shoreline.isNear(scene.level, scene.scene.start, CONFIG), "nor should any of it be near");
			scene.helper.assertTrue(Shoreline.findEntry(scene.level, scene.scene.start, CONFIG,
					scene.level.getRandom()).isEmpty(), "nor have a way in");
		});
	}

	/** The player stands beside it, with no wall in the way. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void aYardPoolDoesNotCount(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.pool(-4, 2, 3, 9, 3);
			assertShore(scene, scene.at(0, GROUND, 5), false, "a pool 8 by 8");
			helper.assertFalse(Shoreline.isNear(scene.level, scene.scene.start, CONFIG), "nor should it be near");
		});
	}

	/** Moats 300 blocks around, with open land on both sides. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void noEntryFromAMoat(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			for (int width : new int[] {2, 4, 5}) {
				int inner = 36;
				int outer = inner + width - 1;
				scene.fill(-outer, GROUND - 1, -outer, outer, GROUND, outer, Blocks.WATER);
				scene.fill(-inner + 1, GROUND - 1, -inner + 1, inner - 1, GROUND, inner - 1, Blocks.STONE);
				assertShore(scene, scene.at(0, GROUND, inner), true, "so much water");
				assertEntry(scene, width == 5, "the banks of a moat " + width + " wide");
			}
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void entersFromTheMiddleOfARiver(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.pool(-25, 22, 25, 26, 2);
			for (int i = 0; i < 20; i++) {
				BlockPos entry = Shoreline.findEntry(scene.level, scene.scene.start, CONFIG, scene.level.getRandom()).orElse(null);
				helper.assertTrue(entry != null, "there should be a way in from a river 5 wide");
				helper.assertValueEqual(entry.getZ(), scene.at(0, 0, 24).getZ(), "the middle of the river");
			}
			scene.fill(-25, GROUND - 1, 24, 25, GROUND - 1, 24, Blocks.STONE);
			assertEntry(scene, false, "water only one block deep in the middle");
		});
	}

	/** The land is then as far from the middle of the water as it can be. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void entersWhereTheWidestWaterIsAskedFor(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			HorrorConfig widest = configWith("{\"deepOneMinWaterWidth\": 16}");
			scene.pool(-20, 18, 20, 33, 2);
			helper.assertTrue(Shoreline.findEntry(scene.level, scene.scene.start, widest, scene.level.getRandom()).isPresent(),
					"there should be a way in from water 16 wide");
			scene.fill(-20, GROUND, 33, 20, GROUND, 33, Blocks.STONE);
			helper.assertTrue(Shoreline.findEntry(scene.level, scene.scene.start, widest, scene.level.getRandom()).isEmpty(),
					"but not from water 15 wide");
		});
	}

	/** One source spreads over more blocks than a coast needs. */
	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void runningWaterDoesNotCount(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			assertShore(scene, scene.lakeWater(), true, "the lake");
			BlockPos.betweenClosed(scene.at(-10, GROUND - 2, 8), scene.at(10, GROUND, 21)).forEach(pos ->
					scene.scene.set(pos, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1)));
			assertShore(scene, scene.lakeWater(), false, "water that runs");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void waterUnderARoofDoesNotCount(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			helper.assertTrue(Shoreline.isNear(scene.level, scene.scene.start, CONFIG), "the lake should be near");
			for (Block roof : new Block[] {Blocks.STONE, Blocks.GLASS, Blocks.OAK_LEAVES}) {
				scene.fill(-11, GROUND + 5, 7, 11, GROUND + 5, 22, roof);
				assertShore(scene, scene.lakeWater(), false, "water under " + roof);
				helper.assertFalse(Shoreline.isNear(scene.level, scene.scene.start, CONFIG), "nor be near");
			}
			// As over a flooded mine, or a cave with a hole in its roof.
			scene.fill(0, GROUND + 5, 11, 2, GROUND + 5, 13, Blocks.AIR);
			assertShore(scene, scene.lakeWater(), false, "water under a hole");
			scene.fill(-11, GROUND + 5, 7, 11, GROUND + 5, 22, Blocks.AIR);
			assertShore(scene, scene.lakeWater(), true, "the lake once more");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void nearGoesByTheDistance(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.lake();
			Vec3 start = scene.scene.start;
			int reach = CONFIG.deepOne().shoreDistance();
			helper.assertValueEqual(Shoreline.findNearest(scene.level, start, CONFIG), Optional.of(scene.at(0, GROUND, 8)),
					"the nearest water");
			helper.assertTrue(Shoreline.isNear(scene.level, start.add(0, 0, 8 - reach + 1), CONFIG), "just within");
			helper.assertFalse(Shoreline.isNear(scene.level, start.add(0, 0, 8 - reach - 1), CONFIG), "just beyond");
			helper.assertFalse(Shoreline.isNear(scene.level, start.add(0, reach + 1, 0), CONFIG), "nor from high above");
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void entersWhereThereIsAWayOut(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			ServerLevel level = scene.level;
			// From 18 to 45 blocks off, so that some of it is too near and some too far.
			scene.pool(-16, 18, 16, 45, 3);
			Vec3 near = scene.scene.start;
			for (int i = 0; i < 50; i++) {
				Optional<BlockPos> entry = Shoreline.findEntry(level, near, CONFIG, level.getRandom());
				helper.assertTrue(entry.isPresent(), "there should be a way in");
				helper.assertTrue(Shoreline.isShoreWater(level, entry.get(), CONFIG), "from shore water");
				double distance = Vec3.atCenterOf(entry.get()).distanceTo(near);
				helper.assertTrue(distance >= CONFIG.deepOne().spawnMinDistance()
				&& distance <= CONFIG.deepOne().spawnMaxDistance(),
						"distance: " + distance);
				BlockPos offset = entry.get().subtract(scene.at(0, 0, 0));
				for (BlockPos round : BlockPos.betweenClosed(entry.get().offset(-2, 0, -2), entry.get().offset(2, 0, 2))) {
					assertShore(scene, round, true, "the water 2 blocks to every side");
				}
				int toBank = Math.min(17 - Math.abs(offset.getX()), offset.getZ() - 17);
				helper.assertTrue(toBank <= 6, "blocks to the nearest bank, other than the far one: " + toBank);
			}
		});
	}

	@GameTest(environment = NIGHT, maxTicks = TIMEOUT)
	public void noEntryWhereTheWaterIsWalledIn(GameTestHelper helper) {
		DeepOneScene.run(helper, scene -> {
			scene.pool(-8, 22, 8, 34, 3);
			assertEntry(scene, true, "an open bank");
			// Round the water itself, then round a yard with the water in it.
			for (int yard : new int[] {1, 3}) {
				for (int height : new int[] {1, 3}) {
					wall(scene, yard, height, Blocks.STONE);
					assertEntry(scene, yard == 3 && height == 1, "a wall " + height + " high, " + yard + " from the water");
					wall(scene, yard, height, Blocks.AIR);
				}
				wall(scene, yard, 1, Blocks.OAK_FENCE);
				assertEntry(scene, false, "a fence " + yard + " from the water");
				wall(scene, yard, 1, Blocks.AIR);
			}
			assertEntry(scene, true, "an open bank once more");
		});
	}

	private static void wall(DeepOneScene scene, int away, int height, Block block) {
		for (BlockPos pos : BlockPos.betweenClosed(-8 - away, 0, 22 - away, 8 + away, height - 1, 34 + away)) {
			if (Math.abs(pos.getX()) == 8 + away || pos.getZ() == 22 - away || pos.getZ() == 34 + away) {
				scene.scene.set(scene.at(pos.getX(), pos.getY(), pos.getZ()), block);
			}
		}
	}

	private static void assertEntry(DeepOneScene scene, boolean expected, String what) {
		boolean found = Shoreline.findEntry(scene.level, scene.scene.start, CONFIG, scene.level.getRandom()).isPresent();
		scene.helper.assertTrue(found == expected, "there should " + (expected ? "" : "not ") + "be a way in past " + what);
	}

	/** One chunk of land with none loaded round it, most of it water that would go on beyond. */
	@GameTest
	public void unloadedLandStaysUnloaded(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ChunkPos chunk = ChunkPos.containing(helper.absolutePos(BlockPos.ZERO).offset(300_000, 0, 300_000));
		level.getChunk(chunk.x(), chunk.z());
		int ground = level.getHeight(Heightmap.Types.WORLD_SURFACE, chunk.getMinBlockX(), chunk.getMinBlockZ()) - 1;
		BlockPos corner = new BlockPos(chunk.getMinBlockX(), ground, chunk.getMinBlockZ());
		// 192 blocks of water at the edge: too few, unless what lies beyond were asked.
		for (BlockPos pos : BlockPos.betweenClosed(corner.below(), corner.offset(11, 0, 15))) {
			// Without these, the game itself would look at the blocks beyond the edge.
			level.setBlock(pos, Blocks.WATER.defaultBlockState(),
					Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE);
		}
		assertAlone(helper, chunk, "building");
		Vec3 middle = Vec3.atCenterOf(corner.offset(14, 1, 8));
		HorrorConfig nearby = configWith("{\"deepOneSpawnMinDistance\": 8}");
		helper.assertFalse(Shoreline.isShoreWater(level, corner.south(8), CONFIG), "the water should not be enough");
		helper.assertFalse(Shoreline.isNear(level, middle, CONFIG), "nor be near");
		helper.assertTrue(Shoreline.findEntry(level, middle, nearby, RandomSource.create()).isEmpty(), "nor have a way in");
		helper.assertFalse(Shoreline.isShoreWater(level, corner.west(), CONFIG), "nor should unloaded land count");
		helper.assertTrue(Shoreline.isNear(level, middle, configWith("{\"deepOneMinWaterSize\": 192}")),
				"where less is enough, it should count");
		assertAlone(helper, chunk, "asking");
		helper.succeed();
	}

	private static void assertAlone(GameTestHelper helper, ChunkPos chunk, String what) {
		ChunkPos.rangeClosed(chunk, 3).filter(other -> !other.equals(chunk)).forEach(other -> helper.assertFalse(
				helper.getLevel().hasChunk(other.x(), other.z()), what + " should not load " + other + " by " + chunk));
	}
}
