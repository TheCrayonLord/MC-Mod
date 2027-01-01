package io.github.thecrayonlord.eldritchhorror.client;

import com.geckolib.renderer.GeoEntityRenderer;
import io.github.thecrayonlord.eldritchhorror.entity.NightGauntEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

public class NightGauntRenderer extends GeoEntityRenderer<NightGauntEntity, LivingEntityRenderState> {
	/** How far its wings and tail can be from its hitbox, in blocks. */
	private static final double REACH_OUTSIDE_HITBOX = 2.5;

	/** The least light that it is drawn in, as if its wet hide caught what there is: without it, it is black on a black sky. */
	private static final int LEAST_LIGHT = 10;

	public NightGauntRenderer(EntityRendererProvider.Context context) {
		super(context, new NightGauntModel());
		this.shadowRadius = 0.7F;
	}

	/** Keeps it from vanishing while only a wing of it is on the screen. */
	@Override
	protected AABB getBoundingBoxForCulling(NightGauntEntity gaunt, float partialTicks) {
		return super.getBoundingBoxForCulling(gaunt, partialTicks).inflate(REACH_OUTSIDE_HITBOX);
	}

	@Override
	protected int getBlockLightLevel(NightGauntEntity gaunt, BlockPos pos) {
		return Math.max(LEAST_LIGHT, super.getBlockLightLevel(gaunt, pos));
	}
}
