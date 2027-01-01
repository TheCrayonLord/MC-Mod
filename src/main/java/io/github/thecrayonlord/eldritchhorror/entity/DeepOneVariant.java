package io.github.thecrayonlord.eldritchhorror.entity;

import com.mojang.serialization.Codec;
import java.util.function.IntFunction;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;

/** How a Deep One is coloured. Each has a texture, named after it, written by {@code tools/make_deep_one_assets.py}. */
public enum DeepOneVariant implements StringRepresentable {
	GREY_GREEN("grey-green"),
	PALE_BELLY("pale-belly"),
	DARK_BRINE("dark-brine");

	/** That of any saved before there were variants. */
	public static final DeepOneVariant DEFAULT = GREY_GREEN;
	public static final Codec<DeepOneVariant> CODEC = StringRepresentable.fromEnum(DeepOneVariant::values);
	private static final IntFunction<DeepOneVariant> BY_ID = ByIdMap.continuous(DeepOneVariant::ordinal, values(),
			ByIdMap.OutOfBoundsStrategy.ZERO);

	private final String name;

	DeepOneVariant(String name) {
		this.name = name;
	}

	/** The name of its texture, in {@code textures/entity}. */
	public String textureName() {
		return "deep_one_" + name.replace('-', '_');
	}

	static DeepOneVariant byId(int id) {
		return BY_ID.apply(id);
	}

	@Override
	public String getSerializedName() {
		return name;
	}
}
