package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherColour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

/**
 * What sort of land a place is in, by the biome tags of the mod. Land that is not loaded is never loaded to look, and
 * has none of them.
 */
public final class Lands {
	private static final TagKey<Biome> SCREECHER_GRAVE_PALE = tag("screecher_grave_pale");
	private static final TagKey<Biome> SCREECHER_ASH_BLACK = tag("screecher_ash_black");

	private Lands() {
	}

	private static TagKey<Biome> tag(String name) {
		return TagKey.create(Registries.BIOME, EldritchHorror.id(name));
	}

	/** The colour of a screecher that appears here. */
	public static ScreecherColour screecherColour(ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos)) {
			return ScreecherColour.of(false, false);
		}
		Holder<Biome> biome = level.getBiome(pos);
		return ScreecherColour.of(biome.is(SCREECHER_GRAVE_PALE), biome.is(SCREECHER_ASH_BLACK));
	}
}
