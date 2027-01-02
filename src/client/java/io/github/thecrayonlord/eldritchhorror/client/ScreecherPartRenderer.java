package io.github.thecrayonlord.eldritchhorror.client;

import io.github.thecrayonlord.eldritchhorror.entity.ScreecherPart;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.NoopRenderer;

/** Draws nothing: the screecher's own model shows its head and claws. */
public class ScreecherPartRenderer extends NoopRenderer<ScreecherPart> {
	public ScreecherPartRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public boolean shouldRender(ScreecherPart part, Frustum frustum, double cameraX, double cameraY, double cameraZ,
			float partialTicks) {
		return false;
	}
}
