package io.github.thecrayonlord.eldritchhorror.item;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.block.ModBlocks;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class ModItems {
	/** How many torn pages there are words for. */
	public static final int TORN_PAGES = 6;

	/** Which of the torn pages one is, from 1. */
	public static final DataComponentType<Integer> PAGE_NUMBER = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, EldritchHorror.id("page_number"),
			DataComponentType.<Integer>builder()
					.persistent(ExtraCodecs.intRange(1, TORN_PAGES))
					.networkSynchronized(ByteBufCodecs.VAR_INT)
					.build());

	/** How many sea idols there are words for. */
	public static final int SEA_IDOLS = 4;

	/** Which of the sea idols one is, from 1. */
	public static final DataComponentType<Integer> IDOL_NUMBER = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, EldritchHorror.id("idol_number"),
			DataComponentType.<Integer>builder()
					.persistent(ExtraCodecs.intRange(1, SEA_IDOLS))
					.networkSynchronized(ByteBufCodecs.VAR_INT)
					.build());

	/**
	 * What the screecher leaves behind when it is driven off. It has no use yet. Fire can drive the screecher off, and
	 * would burn what it drops if it could.
	 */
	public static final Item STRANGE_SINEW = create("strange_sinew", Item::new, new Item.Properties().fireResistant());

	/** What the stranger sometimes leaves where it stood. */
	public static final Item TORN_PAGE = create("torn_page", TornPageItem::new, new Item.Properties().stacksTo(1));

	/** What a night-gaunt leaves when a player kills it. */
	public static final Item GAUNT_HIDE = create("gaunt_hide", Item::new, new Item.Properties());

	/** What a Deep One leaves when it dies. It has no use yet. */
	public static final Item DEEP_SCALE = create("deep_scale", Item::new, new Item.Properties());

	/** What a Deep One seldom leaves when it dies. */
	public static final Item SEA_IDOL = create("sea_idol", SeaIdolItem::new, new Item.Properties().stacksTo(1));

	/** What a tentacle of the kraken leaves when it is cut. */
	public static final Item KRAKEN_TENDON = create("kraken_tendon", Item::new, new Item.Properties());

	/** Placed, it holds night-gaunts back. In the hand it does nothing. */
	public static final Item WARDING_LANTERN = create("warding_lantern",
			properties -> new BlockItem(ModBlocks.WARDING_LANTERN, properties),
			new Item.Properties().useBlockDescriptionPrefix());

	/** Hung on a boat, it keeps the kraken away for a while. */
	public static final Item WARDING_FLOAT = create("warding_float", WardingFloatItem::new, new Item.Properties());

	/** What the kraken leaves when it is killed, and nothing else does. It has no use yet. */
	public static final Item KRAKEN_BEAK = create("kraken_beak", properties -> new DescribedItem(1, properties),
			new Item.Properties());

	/** The same. */
	public static final Item KRAKEN_INK = create("kraken_ink", properties -> new DescribedItem(1, properties),
			new Item.Properties());

	private ModItems() {
	}

	public static void register() {
		// Loading this class registers the items.
	}

	/** The torn page with this number, from 1 to {@link #TORN_PAGES}. */
	public static ItemStack tornPage(int number) {
		ItemStack page = new ItemStack(TORN_PAGE);
		page.set(PAGE_NUMBER, number);
		return page;
	}

	/** The sea idol with this number, from 1 to {@link #SEA_IDOLS}. */
	public static ItemStack seaIdol(int number) {
		ItemStack idol = new ItemStack(SEA_IDOL);
		idol.set(IDOL_NUMBER, number);
		return idol;
	}

	private static Item create(String name, Function<Item.Properties, Item> constructor, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, EldritchHorror.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, constructor.apply(properties.setId(key)));
	}
}
