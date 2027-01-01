package io.github.thecrayonlord.eldritchhorror.item;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

public final class ModItems {
	/** What the screecher leaves behind when it is driven off. It has no use yet. */
	public static final Item STRANGE_SINEW = create("strange_sinew");

	private ModItems() {
	}

	public static void register() {
		// Loading this class registers the items.
	}

	private static Item create(String name) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, EldritchHorror.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key)));
	}
}
