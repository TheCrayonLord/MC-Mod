package io.github.thecrayonlord.eldritchhorror.client.mixin;

import io.github.thecrayonlord.eldritchhorror.client.CarriedPlayerPose;
import io.github.thecrayonlord.eldritchhorror.entity.NightGauntEntity;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The game turns a rider's body after their head, out of the hands of a night-gaunt that holds them by the shoulders. */
@Mixin(AvatarRenderer.class)
abstract class AvatarRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;"
			+ "Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void eldritchhorror$hangFromNightGaunt(Avatar player, AvatarRenderState state, float partialTicks,
			CallbackInfo info) {
		if (player.getVehicle() instanceof NightGauntEntity gaunt) {
			CarriedPlayerPose.apply(state, Mth.rotLerp(partialTicks, gaunt.yBodyRotO, gaunt.yBodyRot),
					Mth.rotLerp(partialTicks, player.yHeadRotO, player.yHeadRot));
		}
	}
}
