package io.github.thecrayonlord.eldritchhorror.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** A page with one line of writing, which its tooltip shows. */
public class TornPageItem extends Item {
	public TornPageItem(Properties properties) {
		super(properties);
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> builder, TooltipFlag flag) {
		Integer number = stack.get(ModItems.PAGE_NUMBER);
		if (number != null) {
			builder.accept(Component.translatable(getDescriptionId() + ".line." + number)
					.withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		}
	}
}
