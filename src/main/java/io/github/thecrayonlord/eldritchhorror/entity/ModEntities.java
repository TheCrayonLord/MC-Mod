package io.github.thecrayonlord.eldritchhorror.entity;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
	private static final ResourceKey<EntityType<?>> SCREECHER_KEY = ResourceKey.create(Registries.ENTITY_TYPE,
			EldritchHorror.id("screecher"));

	/**
	 * Just under 5 blocks tall, as pathfinding rounds its height up to whole blocks. It is never
	 * saved, so a server that stops during a visit cannot leave one behind.
	 */
	public static final EntityType<ScreecherEntity> SCREECHER = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			SCREECHER_KEY, EntityType.Builder.of(ScreecherEntity::new, MobCategory.MONSTER)
					.sized(1.2F, 4.9F)
					.eyeHeight(4.5F)
					.clientTrackingRange(10)
					.noSave()
					.noLootTable()
					.notInPeaceful()
					.build(SCREECHER_KEY));

	private ModEntities() {
	}

	/** To be called once the settings have been read, as the attributes come from them. */
	public static void register() {
		FabricDefaultAttributeRegistry.register(SCREECHER, ScreecherEntity.createAttributes(EldritchHorror.config()));
	}
}
