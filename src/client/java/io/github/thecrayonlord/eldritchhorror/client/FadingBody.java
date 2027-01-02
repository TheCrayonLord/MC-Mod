package io.github.thecrayonlord.eldritchhorror.client;

import com.geckolib.renderer.base.RenderPassInfo;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.pipeline.variant.EntityRenderPipelineVariant;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import net.minecraft.world.level.material.FogType;
import org.jspecify.annotations.Nullable;

/**
 * Draws a solid body that is only half there. The game's own ways of doing that show every box of it through the
 * others, as if it were made of glass. Here only the nearest side of it is seen, whatever lies behind that in it.
 */
final class FadingBody {
	/** As the game draws what can be seen through, but in the order in which it is given. */
	private static final Function<Identifier, RenderType> TYPE = Util.memoize(texture -> RenderType.create(
			"eldritchhorror_fading", RenderSetup.builder(stage -> RenderPipelines.entity(
					new RenderPipelines.EntityParameters(EntityRenderPipelineVariant.TRANSLUCENT, stage)))
					.withTexture("Sampler0", texture).useLightmap().useOverlay().createRenderSetup()));

	private FadingBody() {
	}

	/** Whether it has to be drawn in this way just now. */
	static boolean isFading(RenderPassInfo<?> pass) {
		return ARGB.alpha(pass.renderColor()) < 255;
	}

	/** One that is later in the order is seen through to one before it, but not the other way about. */
	static void submit(RenderPassInfo<?> pass, OrderedSubmitNodeCollector tasks, int order, Identifier texture) {
		SubmitNodeCollection all = collection(tasks, order);
		if (all == null || ARGB.alpha(pass.renderColor()) == 0) {
			return;
		}
		// After all that is behind it, so that this is there to be seen through it. From under water the surface is a part of
		// that, and the game draws it last of all. From above it has to come first, or it would hide this.
		// With improved transparency the game keeps what is drawn so late apart, and every box would show through the others.
		boolean late = pass.cameraState().fogType == FogType.WATER
				&& !Minecraft.getInstance().options.improvedTransparency().get();
		(late ? all.afterTerrain : all.solid).submit(new CustomFeatureRenderer.Submit(pass.poseStack().last().copy(), TYPE.apply(texture),
				(pose, vertices) -> {
					// First it is drawn so that nothing of it is seen. That only leaves how near each spot of it is.
					draw(pass, pose, vertices, ARGB.color(0, pass.renderColor()));
					draw(pass, pose, vertices, pass.renderColor());
				}));
	}

	/** What is to be drawn at this place in the order, or null if something else than the game takes it. */
	static @Nullable SubmitNodeCollection collection(OrderedSubmitNodeCollector tasks, int order) {
		return tasks instanceof SubmitNodeStorage storage ? storage.order(order)
				: tasks instanceof SubmitNodeCollection collection ? collection : null;
	}

	static void draw(RenderPassInfo<?> pass, PoseStack.Pose pose, VertexConsumer vertices, int color) {
		PoseStack poses = pass.poseStack();
		poses.pushPose();
		poses.last().set(pose);
		pass.renderPosed(() -> pass.model().render(pass, vertices, pass.packedLight(), pass.packedOverlay(), color));
		poses.popPose();
	}
}
