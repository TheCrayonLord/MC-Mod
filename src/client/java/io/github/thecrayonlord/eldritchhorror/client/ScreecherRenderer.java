package io.github.thecrayonlord.eldritchhorror.client;

import com.geckolib.renderer.GeoEntityRenderer;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.AABB;

public class ScreecherRenderer extends GeoEntityRenderer<ScreecherEntity, LivingEntityRenderState> {
	/** How far its arms and jaws can be from its hitbox, in blocks. */
	private static final double REACH_OUTSIDE_HITBOX = 3;

	public ScreecherRenderer(EntityRendererProvider.Context context) {
		super(context, new ScreecherModel());
		this.shadowRadius = 0.8F;
	}

	/** Keeps it from vanishing while only an arm of it is on the screen. */
	@Override
	protected AABB getBoundingBoxForCulling(ScreecherEntity screecher, float partialTicks) {
		return super.getBoundingBoxForCulling(screecher, partialTicks).inflate(REACH_OUTSIDE_HITBOX);
	}
}
