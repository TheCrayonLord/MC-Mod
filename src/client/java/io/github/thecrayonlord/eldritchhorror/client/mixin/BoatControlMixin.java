package io.github.thecrayonlord.eldritchhorror.client.mixin;

import io.github.thecrayonlord.eldritchhorror.client.BoatHold;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Slows or holds the boat that this client moves. It still bobs, and still turns. */
@Mixin(AbstractBoat.class)
abstract class BoatControlMixin {
	@ModifyArg(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;"
			+ "move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
	private Vec3 eldritchhorror$hinder(Vec3 movement) {
		AbstractBoat boat = (AbstractBoat) (Object) this;
		// In singleplayer the boats of the server are of this class too.
		float factor = boat.level().isClientSide() ? BoatHold.factorFor(boat.getId()) : 1;
		return factor < 1 ? movement.multiply(factor, 1, factor) : movement;
	}
}
