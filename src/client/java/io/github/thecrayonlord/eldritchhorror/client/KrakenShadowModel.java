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
 * Finds the files of the kraken's shadow by its id. There are two models: {@code kraken_shadow.geo.json}, a flat shade
 * to lay on the water, and {@code kraken_shadow_body.geo.json}, a solid shape for whoever is under water themselves.
 * All of them are written by {@code tools/make_kraken_assets.py}.
 */
public class KrakenShadowModel extends DefaultedEntityGeoModel<KrakenShadowEntity> {
	/** How high the surface is over the shadow. Missing if it is not to be seen from above the water. */
	static final DataTicket<Double> SURFACE = DataTickets.create("eldritchhorror_kraken_surface", Double.class);

	private final Identifier body = buildFormattedModelPath(EldritchHorror.id("kraken_shadow_body"));

	public KrakenShadowModel() {
		super(ModEntities.KRAKEN_SHADOW);
	}

	@Override
	public Identifier getModelResource(GeoRenderState state) {
		return state.hasGeckolibData(SURFACE) ? super.getModelResource(state) : body;
	}
}
