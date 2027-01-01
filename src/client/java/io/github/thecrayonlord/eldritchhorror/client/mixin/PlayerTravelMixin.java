package io.github.thecrayonlord.eldritchhorror.client.mixin;

import io.github.thecrayonlord.eldritchhorror.client.SwimmerHold;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Has the kraken move this client's player while it holds them. They can still look about, strike and use items. */
@Mixin(Player.class)
abstract class PlayerTravelMixin {
	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void eldritchhorror$pull(Vec3 input, CallbackInfo info) {
		if ((Object) this instanceof LocalPlayer player && SwimmerHold.move(player)) {
			info.cancel();
		}
	}
}
