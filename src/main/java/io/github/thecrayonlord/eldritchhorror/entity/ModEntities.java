package io.github.thecrayonlord.eldritchhorror.entity;

import io.github.thecrayonlord.eldritchhorror.EldritchHorror;
import io.github.thecrayonlord.eldritchhorror.core.ScreecherPosture;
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
	private static final ResourceKey<EntityType<?>> SCREECHER_PART_KEY = ResourceKey.create(Registries.ENTITY_TYPE,
			EldritchHorror.id("screecher_part"));
	private static final ResourceKey<EntityType<?>> STRANGER_KEY = ResourceKey.create(Registries.ENTITY_TYPE,
			EldritchHorror.id("stranger"));
	private static final ResourceKey<EntityType<?>> NIGHT_GAUNT_KEY = ResourceKey.create(Registries.ENTITY_TYPE,
			EldritchHorror.id("night_gaunt"));
	private static final ResourceKey<EntityType<?>> DEEP_ONE_KEY = ResourceKey.create(Registries.ENTITY_TYPE,
			EldritchHorror.id("deep_one"));
	private static final ResourceKey<EntityType<?>> KRAKEN_TENTACLE_KEY = ResourceKey.create(Registries.ENTITY_TYPE,
			EldritchHorror.id("kraken_tentacle"));
	private static final ResourceKey<EntityType<?>> KRAKEN_SHADOW_KEY = ResourceKey.create(Registries.ENTITY_TYPE,
			EldritchHorror.id("kraken_shadow"));

	/**
	 * Its size is that in which it stands and appears. It is never saved, so a server that stops during a visit cannot
	 * leave one behind.
	 */
	public static final EntityType<ScreecherEntity> SCREECHER = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			SCREECHER_KEY, EntityType.Builder.of(ScreecherEntity::new, MobCategory.MONSTER)
					.sized((float) ScreecherPosture.STANDING.width(), (float) ScreecherPosture.STANDING.height())
					.eyeHeight((float) ScreecherPosture.STANDING.eyeHeight())
					.clientTrackingRange(10)
					.noSave()
					.noLootTable()
					.notInPeaceful()
					.build(SCREECHER_KEY));

	/** Its size is set as it is placed. Each side places it by itself, so that no moves are sent. Seen from as far as its owner. */
	public static final EntityType<ScreecherPart> SCREECHER_PART = Registry.register(BuiltInRegistries.ENTITY_TYPE,
			SCREECHER_PART_KEY, EntityType.Builder.<ScreecherPart>of(ScreecherPart::new, MobCategory.MISC)
					.sized(0.9F, 1.0F)
					.clientTrackingRange(10)
					.updateInterval(Integer.MAX_VALUE)
					.fireImmune()
					.noSave()
					.noSummon()
					.noLootTable()
					.build(SCREECHER_PART_KEY));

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

	/**
	 * It stands in a ring round a boat, and must be wide enough to be struck from the seats. It is not saved, which
	 * also keeps anyone from riding it or giving it a name.
	 */
	public static final EntityType<KrakenTentacleEntity> KRAKEN_TENTACLE = Registry.register(
			BuiltInRegistries.ENTITY_TYPE, KRAKEN_TENTACLE_KEY,
			EntityType.Builder.<KrakenTentacleEntity>of(KrakenTentacleEntity::new, MobCategory.MISC)
					.sized(1.8F, 4.0F)
					.clientTrackingRange(8)
					.fireImmune()
					.noSave()
					.noSummon()
					.noLootTable()
					.notInPeaceful()
					.build(KRAKEN_TENTACLE_KEY));

	/** As with the tentacles, nobody can ride it or name it, as it is not saved. */
	public static final EntityType<KrakenShadowEntity> KRAKEN_SHADOW = Registry.register(
			BuiltInRegistries.ENTITY_TYPE, KRAKEN_SHADOW_KEY,
			EntityType.Builder.<KrakenShadowEntity>of(KrakenShadowEntity::new, MobCategory.MISC)
					.sized(6.0F, 2.0F)
					.clientTrackingRange(8)
					.fireImmune()
					.noSave()
					.noSummon()
					.noLootTable()
					.notInPeaceful()
					.build(KRAKEN_SHADOW_KEY));

	private ModEntities() {
	}

	/** To be called once the settings have been read, as the attributes come from them. */
	public static void register() {
		FabricDefaultAttributeRegistry.register(SCREECHER, ScreecherEntity.createAttributes(EldritchHorror.config()));
		FabricDefaultAttributeRegistry.register(NIGHT_GAUNT, NightGauntEntity.createAttributes(EldritchHorror.config()));
		FabricDefaultAttributeRegistry.register(DEEP_ONE, DeepOneEntity.createAttributes(EldritchHorror.config()));
		FabricDefaultAttributeRegistry.register(KRAKEN_TENTACLE,
				KrakenTentacleEntity.createAttributes(EldritchHorror.config()));
	}
}
