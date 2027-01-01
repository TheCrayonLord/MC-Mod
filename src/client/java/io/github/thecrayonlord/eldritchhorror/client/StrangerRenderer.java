package io.github.thecrayonlord.eldritchhorror.client;

import com.geckolib.renderer.GeoEntityRenderer;
import io.github.thecrayonlord.eldritchhorror.entity.StrangerEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.phys.AABB;

public class StrangerRenderer extends GeoEntityRenderer<StrangerEntity, EntityRenderState> {
	/** How far its tallest form stands out of its hitbox, in blocks. */
	private static final double REACH_OUTSIDE_HITBOX = 1;

	public StrangerRenderer(EntityRendererProvider.Context context) {
		super(context, new StrangerModel());
		this.shadowRadius = 0.4F;
	}

	/** Keeps it from vanishing while only its head is on the screen. */
	@Override
	protected AABB getBoundingBoxForCulling(StrangerEntity stranger, float partialTicks) {
		return super.getBoundingBoxForCulling(stranger, partialTicks).inflate(REACH_OUTSIDE_HITBOX);
	}
}
