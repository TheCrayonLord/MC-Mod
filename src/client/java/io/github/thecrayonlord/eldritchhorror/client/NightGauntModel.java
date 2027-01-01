package io.github.thecrayonlord.eldritchhorror.client;

import com.geckolib.model.DefaultedEntityGeoModel;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.NightGauntEntity;

/**
 * Finds the night-gaunt's files by its id: {@code geckolib/models/entity/night_gaunt.geo.json},
 * {@code geckolib/animations/entity/night_gaunt.animation.json} and {@code textures/entity/night_gaunt.png}.
 * All three are written by {@code tools/make_night_gaunt_assets.py}.
 */
public class NightGauntModel extends DefaultedEntityGeoModel<NightGauntEntity> {
	public NightGauntModel() {
		super(ModEntities.NIGHT_GAUNT);
	}
}
