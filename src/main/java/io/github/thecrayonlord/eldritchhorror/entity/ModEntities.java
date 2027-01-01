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
	private static final ResourceKey<EntityType<?>> STRANGER_KEY = ResourceKey.create(Registries.ENTITY_TYPE,
			EldritchHorror.id("stranger"));
	private static final ResourceKey<EntityType<?>> NIGHT_GAUNT_KEY = ResourceKey.create(Registries.ENTITY_TYPE,
			EldritchHorror.id("night_gaunt"));
	private static final ResourceKey<EntityType<?>> DEEP_ONE_KEY = ResourceKey.create(Registries.ENTITY_TYPE,
			EldritchHorror.id("deep_one"));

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

	/** Only ever made by a client, to show its player. So it is never saved, and no command can summon it. */
	public static final EntityType<StrangerEntity> STRANGER = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			STRANGER_KEY, EntityType.Builder.<StrangerEntity>of(StrangerEntity::new, MobCategory.MISC)
					.sized(0.6F, 1.9F)
					.noSave()
					.noSummon()
					.noLootTable()
					.build(STRANGER_KEY));

	/**
	 * Its rider hangs by the shoulders: the feet of a player are 1.6 blocks below its own, which is where the hands
	 * of its model are in {@code carry} (tools/make_night_gaunt_assets.py). Their eyes must stay within the
	 * night-gaunt's pick radius, or they cannot hit it. It is never saved, which the entity itself sees to.
	 */
	public static final EntityType<NightGauntEntity> NIGHT_GAUNT = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			NIGHT_GAUNT_KEY, EntityType.Builder.of(NightGauntEntity::new, MobCategory.MONSTER)
					.sized(0.9F, 2.2F)
					.passengerAttachments(-1.0F)
					.clientTrackingRange(10)
					.noLootTable()
					.notInPeaceful()
					.build(NIGHT_GAUNT_KEY));

	/** Under 2 blocks tall and 1 wide, so that it fits wherever a player does. Saved with the world, unlike the others. */
	public static final EntityType<DeepOneEntity> DEEP_ONE = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			DEEP_ONE_KEY, EntityType.Builder.of(DeepOneEntity::new, MobCategory.MONSTER)
					.sized(0.7F, 1.9F)
					.eyeHeight(1.6F)
					.clientTrackingRange(8)
					.noLootTable()
					.notInPeaceful()
					.build(DEEP_ONE_KEY));

	private ModEntities() {
	}

	/** To be called once the settings have been read, as the attributes come from them. */
	public static void register() {
		FabricDefaultAttributeRegistry.register(SCREECHER, ScreecherEntity.createAttributes(EldritchHorror.config()));
		FabricDefaultAttributeRegistry.register(NIGHT_GAUNT, NightGauntEntity.createAttributes(EldritchHorror.config()));
		FabricDefaultAttributeRegistry.register(DEEP_ONE, DeepOneEntity.createAttributes(EldritchHorror.config()));
	}
}
