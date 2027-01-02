package io.github.thecrayonlord.eldritchhorror.mixin;

import io.github.thecrayonlord.eldritchhorror.world.WardingFloats;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Has a boat that is broken drop the float that hangs on it, if it is as good as new. */
@Mixin(VehicleEntity.class)
abstract class VehicleEntityMixin {
	@Inject(method = "destroy(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/Item;)V", at = @At("TAIL"))
	private void eldritchhorror$dropFloat(ServerLevel level, Item dropItem, CallbackInfo info) {
		WardingFloats.onBroken(level, (VehicleEntity) (Object) this);
	}
}
