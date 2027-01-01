package io.github.thecrayonlord.eldritchhorror.client;

import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.StrangerForm;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.StrangerEntity;
import java.util.Locale;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * Finds the files of the form that the stranger has taken, such as
 * {@code geckolib/models/entity/stranger_tall_pale.geo.json} and {@code textures/entity/stranger_tall_pale.png}.
 * The forms share {@code geckolib/animations/entity/stranger.animation.json}. All of them are written by
 * {@code tools/make_stranger_assets.py}.
 */
public class StrangerModel extends DefaultedEntityGeoModel<StrangerEntity> {
	private static final DataTicket<StrangerForm> FORM = DataTickets.create("eldritchhorror_stranger_form",
			StrangerForm.class);

	public StrangerModel() {
		super(ModEntities.STRANGER);
	}

	@Override
	public void addAdditionalStateData(StrangerEntity stranger, @Nullable Object relatedObject, GeoRenderState state) {
		state.addGeckolibData(FORM, stranger.form());
	}

	@Override
	public Identifier getModelResource(GeoRenderState state) {
		return buildFormattedModelPath(fileName(state));
	}

	@Override
	public Identifier getTextureResource(GeoRenderState state) {
		return buildFormattedTexturePath(fileName(state));
	}

	private static Identifier fileName(GeoRenderState state) {
		StrangerForm form = state.getOrDefaultGeckolibData(FORM, StrangerForm.HAT_AND_COAT);
		return EldritchHorror.id("stranger_" + form.name().toLowerCase(Locale.ROOT));
	}
}
