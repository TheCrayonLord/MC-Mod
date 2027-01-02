package io.github.thecrayonlord.eldritchhorror.mixin;

import io.github.thecrayonlord.eldritchhorror.entity.ScreecherPart;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Has the thrust of a spear at a screecher's head or claw hit the screecher, as other blows do by way of an event. */
@Mixin(Player.class)
abstract class PlayerMixin {
	@ModifyVariable(method = "stabAttack", at = @At("HEAD"), argsOnly = true)
	private Entity eldritchhorror$stabTheWhole(Entity target) {
		return ScreecherPart.wholeOf(target);
	}
}
