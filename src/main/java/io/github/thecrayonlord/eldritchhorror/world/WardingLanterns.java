package io.github.thecrayonlord.eldritchhorror.world;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.block.ModBlocks;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;

/**
 * Finds the warding lanterns that players have placed. Each is a point of interest, of which the game keeps
 * and saves a record however the block comes or goes, so that no blocks need to be searched.
 */
public final class WardingLanterns {
	private static final ResourceKey<PoiType> POINT_OF_INTEREST =
			ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, EldritchHorror.id("warding_lantern"));
	/** No villager claims one. */
	private static final int CLAIMS = 0;
	/** How near a villager must come to reach it. None does, but the game wants a number. */
	private static final int VILLAGER_REACH = 1;

	private WardingLanterns() {
	}

	/** To be called once the blocks are registered. */
	public static void register() {
		PoiTypes.register(POINT_OF_INTEREST,
				Set.copyOf(ModBlocks.WARDING_LANTERN.getStateDefinition().getPossibleStates()), CLAIMS, VILLAGER_REACH);
	}

	/** Whether a placed warding lantern is within this many blocks, measured straight to it. Loads no land. */
	public static boolean isNear(ServerLevel level, BlockPos pos, int radius) {
		return level.getPoiManager().getInRange(WardingLanterns::isLantern, pos, radius, PoiManager.Occupancy.ANY)
				.findAny().isPresent();
	}

	private static boolean isLantern(Holder<PoiType> type) {
		return type.is(POINT_OF_INTEREST);
	}
}
