package io.github.thecrayonlord.eldritchhorror.client;

import com.geckolib.model.DefaultedEntityGeoModel;
import io.github.thecrayonlord.eldritchhorror.entity.ModEntities;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;

/**
 * Finds the screecher's files by its id: {@code geckolib/models/entity/screecher.geo.json},
 * {@code geckolib/animations/entity/screecher.animation.json} and {@code textures/entity/screecher.png}.
 * All three are written by {@code tools/make_screecher_assets.py}.
 */
public class ScreecherModel extends DefaultedEntityGeoModel<ScreecherEntity> {
	public ScreecherModel() {
		super(ModEntities.SCREECHER);
	}
}
