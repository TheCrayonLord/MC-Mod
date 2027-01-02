package io.github.thecrayonlord.eldritchhorror.gametest;

import io.github.thecrayonlord.eldritchhorror.core.ScreecherColour;
import io.github.thecrayonlord.eldritchhorror.world.Lands;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

/** Tests of what the mod makes of a place by its biome. */
public class LandsGameTest {
	private static final Set<ResourceKey<Biome>> GRAVE_PALE = Set.of(Biomes.SNOWY_PLAINS, Biomes.ICE_SPIKES,
			Biomes.SNOWY_TAIGA, Biomes.SNOWY_BEACH, Biomes.SNOWY_SLOPES, Biomes.GROVE, Biomes.FROZEN_PEAKS,
			Biomes.JAGGED_PEAKS, Biomes.FROZEN_RIVER, Biomes.FROZEN_OCEAN, Biomes.DEEP_FROZEN_OCEAN, Biomes.ICE_CAVES);
	private static final Set<ResourceKey<Biome>> ASH_BLACK = Set.of(Biomes.SWAMP, Biomes.MANGROVE_SWAMP,
			Biomes.DARK_FOREST, Biomes.PALE_GARDEN, Biomes.JUNGLE, Biomes.SPARSE_JUNGLE, Biomes.BAMBOO_JUNGLE,
			Biomes.DESERT, Biomes.BADLANDS, Biomes.ERODED_BADLANDS, Biomes.WOODED_BADLANDS);

	/** Land whose biome a test changes, and which is as it was once closed. */
	record Land(ServerLevel level, BlockPos middle, int reach, Holder<Biome> before) implements AutoCloseable {
		/** Biomes are kept for 4 blocks at a time, and blurred at their edges. */
		private static final int BLUR = 8;
		/** The game fills no more than 32768 blocks in one go. */
		private static final int MOST_AT_ONCE = 32;

		Land(ServerLevel level, BlockPos middle) {
			this(level, middle, BLUR);
		}

		Land(ServerLevel level, BlockPos middle, int reach) {
			this(level, middle, reach, level.getBiome(middle));
		}

		void set(ResourceKey<Biome> biome) {
			fill(level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(biome));
		}

		private void fill(Holder<Biome> biome) {
			for (int x = -reach; x <= reach; x += MOST_AT_ONCE) {
				for (int z = -reach; z <= reach; z += MOST_AT_ONCE) {
					FillBiomeCommand.fill(level, middle.offset(x, -BLUR, z), middle.offset(
							Math.min(reach, x + MOST_AT_ONCE - 1), BLUR, Math.min(reach, z + MOST_AT_ONCE - 1)), biome)
							.ifRight(e -> {
								throw new IllegalStateException(e);
							});
				}
			}
		}

		@Override
		public void close() {
			fill(before);
		}
	}

	@GameTest
	public void theScreechersColourGoesByTheBiome(GameTestHelper helper) {
		BlockPos spot = helper.absolutePos(new BlockPos(3, 2, 3));
		Set<ResourceKey<Biome>> seen = new HashSet<>();
		try (Land land = new Land(helper.getLevel(), spot)) {
			for (ResourceKey<Biome> biome : helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME)
					.listElementIds().toList()) {
				land.set(biome);
				ScreecherColour expected = GRAVE_PALE.contains(biome) ? ScreecherColour.GRAVE_PALE
						: ASH_BLACK.contains(biome) ? ScreecherColour.ASH_BLACK : ScreecherColour.BONE_GREY;
				helper.assertValueEqual(Lands.screecherColour(helper.getLevel(), spot), expected,
						"colour in " + biome.identifier());
				seen.add(biome);
			}
		}
		helper.assertTrue(seen.containsAll(GRAVE_PALE) && seen.containsAll(ASH_BLACK), "every biome should be tried");
		helper.succeed();
	}

	/** Nobody is there to load it, and it stays that way. */
	@GameTest
	public void landThatIsNotLoadedHasNoColourOfItsOwn(GameTestHelper helper) {
		BlockPos far = new BlockPos(900_000, 70, 900_000);
		helper.assertValueEqual(Lands.screecherColour(helper.getLevel(), far), ScreecherColour.BONE_GREY, "colour");
		helper.assertFalse(helper.getLevel().isLoaded(far), "the land should not have been loaded");
		helper.succeed();
	}
}
