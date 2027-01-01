package io.github.thecrayonlord.eldritchhorror.gametest;

import io.github.thecrayonlord.eldritchhorror.world.DeepWater;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Tests of what the kraken asks of the water under a boat. Places are given within the test's own area. */
public class DeepWaterGameTest {
	/* The pool is one column with stone round it, so that nothing flows. Its highest water is at this height. */
	private static final int TOP = 6;

	/** Fills the column downwards from the top with water to this depth, standing on stone. */
	private static void column(GameTestHelper helper, int depth) {
		for (int y = TOP; y >= TOP - depth; y--) {
			for (BlockPos pos : BlockPos.betweenClosed(0, y, 0, 2, y, 2)) {
				boolean middle = pos.getX() == 1 && pos.getZ() == 1 && y > TOP - depth;
				set(helper, pos.immutable(), middle ? Blocks.WATER.defaultBlockState() : Blocks.STONE.defaultBlockState());
			}
		}
	}

	private static void set(GameTestHelper helper, BlockPos pos, BlockState state) {
		helper.getLevel().setBlock(helper.absolutePos(pos), state,
				Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE);
	}

	/** The depth under something this high above the bottom of the highest water block, as a floating boat is. */
	private static int depth(GameTestHelper helper, double above, int limit) {
		BlockPos top = helper.absolutePos(new BlockPos(1, TOP, 1));
		return DeepWater.depthBelow(helper.getLevel(), top.getX() + 0.5, top.getY() + above, top.getZ() + 0.5, limit);
	}

	@GameTest
	public void measuresADeepPoolUpToTheLimit(GameTestHelper helper) {
		column(helper, 6);
		helper.assertValueEqual(depth(helper, 1, 64), 6, "from the air right over the water");
		helper.assertValueEqual(depth(helper, 0.7, 64), 5, "from within the highest water, which is not under it");
		helper.assertValueEqual(depth(helper, 1, 4), 4, "no further than the limit");
		helper.assertValueEqual(depth(helper, 1, 0), 0, "not at all");
		helper.succeed();
	}

	@GameTest
	public void measuresAShallowPool(GameTestHelper helper) {
		column(helper, 2);
		helper.assertValueEqual(depth(helper, 1, 64), 2, "to the bottom");
		helper.succeed();
	}

	@GameTest
	public void countsOnlyWaterThatFillsItsBlock(GameTestHelper helper) {
		column(helper, 6);
		BlockPos third = new BlockPos(1, TOP - 2, 1);
		for (Block ice : new Block[] {Blocks.ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.FROSTED_ICE}) {
			set(helper, third, ice.defaultBlockState());
			helper.assertValueEqual(depth(helper, 1, 64), 2, "down to " + ice);
		}
		set(helper, third, Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED, true));
		helper.assertValueEqual(depth(helper, 1, 64), 2, "down to a waterlogged slab");
		set(helper, third, Blocks.OAK_FENCE.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true));
		helper.assertValueEqual(depth(helper, 1, 64), 2, "down to a waterlogged fence");
		set(helper, third, Blocks.KELP_PLANT.defaultBlockState());
		helper.assertValueEqual(depth(helper, 1, 64), 6, "through kelp");
		set(helper, third, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
		helper.assertValueEqual(depth(helper, 1, 64), 6, "through falling water");
		set(helper, third, Blocks.LAVA.defaultBlockState());
		helper.assertValueEqual(depth(helper, 1, 64), 2, "down to lava");

		// Ice over the water: nothing is under a boat that is on it but the ice.
		set(helper, third, Blocks.WATER.defaultBlockState());
		set(helper, new BlockPos(1, TOP, 1), Blocks.ICE.defaultBlockState());
		helper.assertValueEqual(depth(helper, 1, 64), 0, "over ice");
		helper.succeed();
	}

	/** Far from everything that is loaded, both with and without the one chunk beside the one asked about. */
	@GameTest
	public void unloadedLandIsNeitherDeepNorOcean(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos far = helper.absolutePos(BlockPos.ZERO).offset(-300_000, 0, -300_000);
		ChunkPos chunk = ChunkPos.containing(far);
		helper.assertValueEqual(DeepWater.depthBelow(level, far.getX(), level.getSeaLevel(), far.getZ(), 64), 0,
				"the depth of unloaded land");
		helper.assertFalse(DeepWater.isOcean(level, far), "unloaded land is not ocean");
		helper.assertFalse(level.hasChunk(chunk.x(), chunk.z()), "asking should load nothing");
		helper.succeed();
	}

	/** Biomes are set and put back within one tick, so that no other test sees them. */
	@GameTest
	public void onlyOceanBiomesAreOcean(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
		// Biomes are kept for every 4 blocks, and what is asked for a block is blurred between neighbours.
		BlockPos from = pos.offset(-8, -8, -8);
		BlockPos to = pos.offset(8, 8, 8);
		Map<ResourceKey<Biome>, Boolean> biomes = new LinkedHashMap<>();
		biomes.put(Biomes.OCEAN, true);
		biomes.put(Biomes.PLAINS, false);
		biomes.put(Biomes.DEEP_OCEAN, true);
		biomes.put(Biomes.RIVER, false);
		biomes.put(Biomes.FROZEN_OCEAN, true);
		biomes.put(Biomes.SWAMP, false);
		biomes.put(Biomes.WARM_OCEAN, true);
		biomes.put(Biomes.BEACH, false);
		ResourceKey<Biome> before = level.getBiome(pos).unwrapKey().orElseThrow();
		try {
			biomes.forEach((biome, ocean) -> {
				setBiome(level, from, to, biome);
				helper.assertTrue(DeepWater.isOcean(level, pos) == ocean,
						biome.identifier() + " should " + (ocean ? "" : "not ") + "be ocean");
			});
		} finally {
			setBiome(level, from, to, before);
		}
		helper.succeed();
	}

	private static void setBiome(ServerLevel level, BlockPos from, BlockPos to, ResourceKey<Biome> biome) {
		FillBiomeCommand.fill(level, from, to,
				level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(biome));
	}
}
