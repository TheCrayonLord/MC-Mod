package io.github.thecrayonlord.eldritchhorror.client;

import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenShadowEntity;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import net.minecraft.resources.Identifier;

/**
 * Finds the files of the kraken's body by its id. There are two models: {@code kraken_shadow_body.geo.json}, for whoever
 * is under water themselves, and {@code kraken_shadow.geo.json}, a flat shade of it to lay on the water. That has a
 * second texture, for when it has its arms spread. All of them are written by {@code tools/make_kraken_assets.py}.
 */
public class KrakenShadowModel extends DefaultedEntityGeoModel<KrakenShadowEntity> {
	/** How high the surface is over the shadow. Missing if it is not to be seen from above the water. */
	static final DataTicket<Double> SURFACE = DataTickets.create("eldritchhorror_kraken_surface", Double.class);

	private final Identifier body = buildFormattedModelPath(EldritchHorror.id("kraken_shadow_body"));
	private final Identifier bodyTexture = buildFormattedTexturePath(EldritchHorror.id("kraken_shadow_body"));
	private final Identifier spread = buildFormattedTexturePath(EldritchHorror.id("kraken_shadow_reach"));

	public KrakenShadowModel() {
		super(ModEntities.KRAKEN_SHADOW);
	}

	@Override
	public Identifier getModelResource(GeoRenderState state) {
		return state.hasGeckolibData(SURFACE) ? super.getModelResource(state) : body;
	}

	@Override
	public Identifier getTextureResource(GeoRenderState state) {
		return state.hasGeckolibData(SURFACE) ? super.getTextureResource(state) : bodyTexture;
	}

	/** The shade with its arms spread. */
	Identifier spreadTexture() {
		return spread;
	}
}
