package io.github.thecrayonlord.eldritchhorror.item;

import io.github.thecrayonlord.eldritchhorror.world.WardingFloats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;

/** Hung on a boat, it keeps the kraken away: see {@link WardingFloats}, which also sees to using it on a boat from outside. */
public class WardingFloatItem extends DescribedItem {
	private static final int LINES = 4;

	public WardingFloatItem(Properties properties) {
		super(LINES, properties);
	}

	/** One who sits in a boat cannot aim at it, so for them it goes on that one. */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		return player.getVehicle() instanceof AbstractBoat boat
				? WardingFloats.use(player, boat, player.getItemInHand(hand)) : InteractionResult.PASS;
	}
}
