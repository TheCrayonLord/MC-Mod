package io.github.thecrayonlord.eldritchhorror.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.datafixers.util.Either;
import io.github.thecrayonlord.eldritchhorror.entity.ScreecherPart;
import java.util.Collection;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.KineticWeapon;
import net.minecraft.world.item.component.PiercingWeapon;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Has a thrust or a charge with a spear hit a screecher once, through however many of its parts it goes. Other blows come by
 * way of an event, and these do not.
 */
@Mixin({PiercingWeapon.class, KineticWeapon.class})
abstract class SpearMixin {
	@ModifyExpressionValue(method = {"attack", "damageEntities"}, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/projectile/ProjectileUtil;getHitEntitiesAlong("
					+ "Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/component/AttackRange;"
					+ "Ljava/util/function/Predicate;Lnet/minecraft/world/level/ClipContext$Block;)"
					+ "Lcom/mojang/datafixers/util/Either;"))
	private Either<BlockHitResult, Collection<EntityHitResult>> eldritchhorror$hitTheWhole(
			Either<BlockHitResult, Collection<EntityHitResult>> hits, @Local(argsOnly = true) LivingEntity attacker) {
		return hits.mapRight(entities -> ScreecherPart.wholesOf(entities, attacker));
	}
}
