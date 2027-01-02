package io.github.thecrayonlord.eldritchhorror.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherPart;
import java.util.Collection;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Has an arrow that goes through several parts of a screecher hit it once, and not again once it has gone on. */
@Mixin(AbstractArrow.class)
abstract class AbstractArrowMixin {
	@ModifyReturnValue(method = "findHitEntities", at = @At("RETURN"))
	private Collection<EntityHitResult> eldritchhorror$hitTheWhole(Collection<EntityHitResult> hits) {
		return ScreecherPart.wholesOf(hits);
	}

	/** It knows by their ids whom it has gone through. */
	@ModifyExpressionValue(method = "canHitEntity", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/Entity;getId()I"))
	private int eldritchhorror$idOfTheWhole(int id, @Local(argsOnly = true) Entity target) {
		return ScreecherPart.wholeOf(target).getId();
	}
}
