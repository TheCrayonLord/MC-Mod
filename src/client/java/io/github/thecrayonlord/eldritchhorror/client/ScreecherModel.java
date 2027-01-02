package io.github.thecrayonlord.eldritchhorror.client;

import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherColour;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * Finds the screecher's files by its id: {@code geckolib/models/entity/screecher.geo.json} and
 * {@code geckolib/animations/entity/screecher.animation.json}, written by {@code tools/make_screecher_assets.py}.
 * The texture is that of its colour, such as {@code textures/entity/screecher_ash_black.png}. For now all three are
 * copies of the one that the script writes, {@code screecher.png}.
 */
public class ScreecherModel extends DefaultedEntityGeoModel<ScreecherEntity> {
	private static final DataTicket<ScreecherColour> COLOUR = DataTickets.create("eldritchhorror_screecher_colour",
			ScreecherColour.class);

	public ScreecherModel() {
		super(ModEntities.SCREECHER);
	}

	@Override
	public void addAdditionalStateData(ScreecherEntity screecher, @Nullable Object relatedObject, GeoRenderState state) {
		state.addGeckolibData(COLOUR, screecher.colour());
	}

	@Override
	public Identifier getTextureResource(GeoRenderState state) {
		ScreecherColour colour = state.getOrDefaultGeckolibData(COLOUR, ScreecherColour.BONE_GREY);
		return buildFormattedTexturePath(EldritchHorror.id(colour.textureName()));
	}
}
