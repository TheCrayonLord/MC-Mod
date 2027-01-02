package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.HorrorConfig;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherColour;
import io.github.thecrayonlord.eldritchhorror.core.StrangerPlace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Tells what kind of land a place is, for the looks that depend on it. The mod's own biome tags decide, so that a
 * data pack can add to them. Land that is not loaded is never loaded to look, and has none of them.
 */
public final class Lands {
	private static final TagKey<Biome> SCREECHER_GRAVE_PALE = tag("screecher_grave_pale");
	private static final TagKey<Biome> SCREECHER_ASH_BLACK = tag("screecher_ash_black");
	private static final TagKey<Biome> STRANGER_WATER = tag("stranger_water");
	private static final TagKey<Biome> STRANGER_FOREST = tag("stranger_forest");
	/** How many blocks across water must be, both ways, to count as more than a puddle or a ditch. */
	private static final int POOL_WIDTH = 3;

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

	/** What the land is like where the player stands. Land that is not loaded is not looked at. */
	public static StrangerPlace strangerPlace(ServerPlayer player, HorrorConfig c) {
		ServerLevel level = player.level();
		BlockPos pos = player.blockPosition();
		return StrangerPlace.of(
				Shoreline.isPoolNear(level, player.position(), c.stranger().waterDistance(), POOL_WIDTH),
				level.getBiome(pos).is(STRANGER_WATER),
				isRainingOver(level, pos),
				level.getBiome(pos).is(STRANGER_FOREST));
	}

	/**
	 * Whether rain falls on the land here, or on the roof over it. Snow is not rain. The game's own question asks for
	 * the light too, which takes time to follow a change.
	 */
	private static boolean isRainingOver(ServerLevel level, BlockPos pos) {
		BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos);
		return level.isRaining()
				&& level.getBiome(top).value().getPrecipitationAt(top, level.getSeaLevel()) == Biome.Precipitation.RAIN;
	}
}
