package io.github.thecrayonlord.eldritchhorror.client;

import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.entity.DeepOneEntity;
import io.github.thecrayonlord.eldritchhorror.entity.DeepOneVariant;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import java.util.Locale;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * Finds the Deep One's files by its id: {@code geckolib/models/entity/deep_one.geo.json} and
 * {@code geckolib/animations/entity/deep_one.animation.json}. The texture is that of its variant, such as
 * {@code textures/entity/deep_one_dark_brine.png}. All of them are written by {@code tools/make_deep_one_assets.py}.
 */
public class DeepOneModel extends DefaultedEntityGeoModel<DeepOneEntity> {
	private static final DataTicket<DeepOneVariant> VARIANT = DataTickets.create("eldritchhorror_deep_one_variant",
			DeepOneVariant.class);

	public DeepOneModel() {
		super(ModEntities.DEEP_ONE);
	}

	@Override
	public void addAdditionalStateData(DeepOneEntity deepOne, @Nullable Object relatedObject, GeoRenderState state) {
		state.addGeckolibData(VARIANT, deepOne.variant());
	}

	@Override
	public Identifier getTextureResource(GeoRenderState state) {
		DeepOneVariant variant = state.getOrDefaultGeckolibData(VARIANT, DeepOneVariant.DEFAULT);
		return buildFormattedTexturePath(EldritchHorror.id("deep_one_" + variant.name().toLowerCase(Locale.ROOT)));
	}
}
