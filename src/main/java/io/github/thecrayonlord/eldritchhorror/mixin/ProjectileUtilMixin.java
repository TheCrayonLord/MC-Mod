package io.github.thecrayonlord.eldritchhorror.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenShadowEntity;
import io.github.thecrayonlord.eldritchhorror.entity.KrakenTentacleEntity;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lets a tentacle be hit all the way up. The game looks for what a look, a blow or an arrow hits by where things have
 * their feet, and no farther down than some blocks. It would miss one that is struck at the surface while its foot is
 * far below, with a swimmer. And lets one whom a tentacle holds at the kraken's beak aim at either of them.
 */
@Mixin(ProjectileUtil.class)
abstract class ProjectileUtilMixin {
	@Unique
	private static final String GET_ENTITIES = "Lnet/minecraft/world/level/Level;getEntities("
			+ "Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;";

	/** For what a look finds, and so a blow. */
	@WrapOperation(method = "getEntityHitResult(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;"
			+ "Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;D)"
			+ "Lnet/minecraft/world/phys/EntityHitResult;", at = @At(value = "INVOKE", target = GET_ENTITIES))
	private static List<Entity> eldritchhorror$findWhatIsAimedAt(Level level, Entity except, AABB area,
			Predicate<Entity> matching, Operation<List<Entity>> original, @Local(argsOnly = true, ordinal = 0) Vec3 from,
			@Local(argsOnly = true, ordinal = 1) Vec3 to) {
		return KrakenShadowEntity.aimedAt(KrakenTentacleEntity.withTallOnes(original.call(level, except, area, matching),
				level, except, area, matching), from, to);
	}

	/** For what flies. */
	@WrapOperation(method = {"getEntityHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;"
			+ "Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;"
			+ "Ljava/util/function/Predicate;F)Lnet/minecraft/world/phys/EntityHitResult;", "getManyEntityHitResult*"},
			require = 2, at = @At(value = "INVOKE", target = GET_ENTITIES))
	private static List<Entity> eldritchhorror$findTallTentacles(Level level, Entity except, AABB area,
			Predicate<Entity> matching, Operation<List<Entity>> original) {
		return KrakenTentacleEntity.withTallOnes(original.call(level, except, area, matching), level, except, area, matching);
	}
}
