package io.github.thecrayonlord.eldritchhorror.mixin;

import io.github.thecrayonlord.eldritchhorror.world.KrakenDirector;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Relative;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tells of teleports by command. Afterwards a boat that was teleported looks the same as one that a changed client
 * moved, and a rider who was the same as one who got out. Ender pearls do not come this way.
 */
@Mixin(Entity.class)
abstract class EntityMixin {
	@Inject(method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FFZ)Z", at = @At("HEAD"))
	private void eldritchhorror$onTeleport(ServerLevel level, double x, double y, double z, Set<Relative> relatives,
			float yRot, float xRot, boolean resetCamera, CallbackInfoReturnable<Boolean> info) {
		KrakenDirector.onTeleport((Entity) (Object) this);
	}
}
