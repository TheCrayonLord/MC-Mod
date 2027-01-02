package io.github.thecrayonlord.eldritchhorror.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.thecrayonlord.eldritchhorror.client.WardingFloatRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.AbstractBoatRenderer;
import net.minecraft.client.renderer.entity.state.BoatRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hangs the warding float on the boats that have one, so that it rocks with them. */
@Mixin(AbstractBoatRenderer.class)
abstract class BoatRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;"
			+ "Lnet/minecraft/client/renderer/entity/state/BoatRenderState;F)V", at = @At("TAIL"))
	private void eldritchhorror$extractFloat(AbstractBoat boat, BoatRenderState state, float partialTicks, CallbackInfo info) {
		WardingFloatRenderer.extract(boat, state);
	}

	@Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;"
			+ "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;"
			+ "Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V", at = @At(value = "INVOKE",
			target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
	private void eldritchhorror$drawFloat(BoatRenderState state, PoseStack pose, SubmitNodeCollector tasks,
			CameraRenderState camera, CallbackInfo info) {
		WardingFloatRenderer.submit(state, pose, tasks, camera);
	}
}
