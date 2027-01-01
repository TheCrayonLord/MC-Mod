package io.github.thecrayonlord.eldritchhorror.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** A small carving with a saying to it, which its tooltip shows. */
public class SeaIdolItem extends Item {
	public SeaIdolItem(Properties properties) {
		super(properties);
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> builder, TooltipFlag flag) {
		Integer number = stack.get(ModItems.IDOL_NUMBER);
		if (number != null) {
			builder.accept(Component.translatable(getDescriptionId() + ".line." + number)
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		}
	}
}
