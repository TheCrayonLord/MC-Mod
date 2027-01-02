package io.github.thecrayonlord.eldritchhorror.mixin;

import io.github.thecrayonlord.eldritchhorror.world.KrakenDirector;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Tells of every way in which the server moves a player: commands, portals, ender pearls and chorus fruit. Afterwards
 * they look the same as one whose changed client moved them, whom the kraken would pull back. Also keeps one whom it
 * holds in the water from getting into a boat, or onto anything else.
 */
@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
	@Inject(method = "teleport", at = @At("HEAD"))
	private void eldritchhorror$onTeleport(TeleportTransition transition, CallbackInfoReturnable<ServerPlayer> info) {
		KrakenDirector.onMoved((ServerPlayer) (Object) this);
	}

	@Inject(method = "startRiding", at = @At("HEAD"), cancellable = true)
	private void eldritchhorror$onStartRiding(Entity vehicle, boolean force, boolean sendEventAndTriggers,
			CallbackInfoReturnable<Boolean> info) {
		if (!KrakenDirector.mayGetOnto((ServerPlayer) (Object) this, vehicle)) {
			info.setReturnValue(false);
		}
	}

	@Inject(method = "teleportTo(DDD)V", at = @At("HEAD"))
	private void eldritchhorror$onTeleport(double x, double y, double z, CallbackInfo info) {
		KrakenDirector.onMoved((ServerPlayer) (Object) this);
	}

	@Inject(method = "teleportRelative", at = @At("HEAD"))
	private void eldritchhorror$onTeleportRelative(double dx, double dy, double dz, CallbackInfo info) {
		KrakenDirector.onMoved((ServerPlayer) (Object) this);
	}
}
