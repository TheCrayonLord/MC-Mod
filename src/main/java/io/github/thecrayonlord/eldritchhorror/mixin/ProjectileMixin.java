package io.github.thecrayonlord.eldritchhorror.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherPart;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Has what flies at a screecher's head or claw hit the screecher, with all that it does to whom it hits. It flies on through
 * one that is behind a block.
 */
@Mixin(Projectile.class)
abstract class ProjectileMixin {
	@ModifyReturnValue(method = "canHitEntity", at = @At("RETURN"))
	private boolean eldritchhorror$canHitPart(boolean can, Entity target) {
		Projectile self = (Projectile) (Object) this;
		return can && (!(target instanceof ScreecherPart part)
				|| part.isOpenTo(self.position(), self.position().add(self.getDeltaMovement())));
	}

	@ModifyVariable(method = "hitTargetOrDeflectSelf", at = @At("HEAD"), argsOnly = true)
	private HitResult eldritchhorror$hitTheWhole(HitResult hit) {
		return hit instanceof EntityHitResult on ? ScreecherPart.wholeOf(on) : hit;
	}
}
