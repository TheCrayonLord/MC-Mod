package io.github.thecrayonlord.eldritchhorror.client;

import com.geckolib.renderer.GeoEntityRenderer;
import io.github.thecrayonlord.eldritchhorror.entity.DeepOneEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.AABB;

public class DeepOneRenderer extends GeoEntityRenderer<DeepOneEntity, LivingEntityRenderState> {
	/** How far its arms and legs can be from its hitbox, in blocks. */
	private static final double REACH_OUTSIDE_HITBOX = 1;

	public DeepOneRenderer(EntityRendererProvider.Context context) {
		super(context, new DeepOneModel());
		this.shadowRadius = 0.5F;
	}

	/** Keeps it from vanishing while only an arm or a foot of it is on the screen. */
	@Override
	protected AABB getBoundingBoxForCulling(DeepOneEntity deepOne, float partialTicks) {
		return super.getBoundingBoxForCulling(deepOne, partialTicks).inflate(REACH_OUTSIDE_HITBOX);
	}
}
