package io.github.thecrayonlord.eldritchhorror.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** An item whose tooltip says what it is, in this many lines. */
public class DescribedItem extends Item {
	private final int lines;

	public DescribedItem(int lines, Properties properties) {
		super(properties);
		this.lines = lines;
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
			Consumer<Component> builder, TooltipFlag flag) {
		for (int line = 1; line <= lines; line++) {
			builder.accept(Component.translatable(getDescriptionId() + ".tooltip." + line).withStyle(ChatFormatting.GRAY));
		}
	}
}
