package io.github.thecrayonlord.eldritchhorror.block;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class ModBlocks {
	/** Keeps night-gaunts from taking anyone near where it is placed. */
	public static final Block WARDING_LANTERN = create("warding_lantern", LanternBlock::new,
			BlockBehaviour.Properties.of()
					.mapColor(MapColor.COLOR_BLACK)
					.forceSolidOn()
					// It breaks at one touch, but resists explosions as an ordinary lantern does.
					.strength(0.0F, 3.5F)
					.sound(BlockSoundSets.LANTERN)
					.lightLevel(state -> 10)
					.noOcclusion()
					.pushReaction(PushReaction.POPPED));

	private ModBlocks() {
	}

	public static void register() {
		// Loading this class registers the blocks.
	}

	private static Block create(String name, Function<BlockBehaviour.Properties, Block> constructor,
			BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, EldritchHorror.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, constructor.apply(properties.setId(key)));
	}
}
