package com.bathcrimsonthin.slimearisemod.entity;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public class ModEntities {

    public static final EntityType<BlazeSlimeEntity> BLAZE_SLIME = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "blaze_slime"),
            EntityType.Builder.of(BlazeSlimeEntity::new, MobCategory.MONSTER)
                    .sized(0.5202f, 0.5202f)
                    .eyeHeight(0.325f)
                    .spawnDimensionsScale(4.0f)
                    .clientTrackingRange(10)
                    .fireImmune() // 炎・溶岩耐性
                    .build("blaze_slime")
    );

    public static final EntityType<RabbitSlimeEntity> RABBIT_SLIME = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "rabbit_slime"),
            EntityType.Builder.of(RabbitSlimeEntity::new, MobCategory.MONSTER)
                    .sized(0.5202F, 0.5202F)
                    .eyeHeight(0.325f)
                    .spawnDimensionsScale(4.0f)
                    .clientTrackingRange(10)
                    .build("rabbit_slime")
    );

    public static final EntityType<BombSlimeEntity> BOMB_SLIME = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "bomb_slime"),
            EntityType.Builder.of(BombSlimeEntity::new, MobCategory.MONSTER)
                    .sized(0.5202F, 0.5202F)
                    .eyeHeight(0.325f)
                    .spawnDimensionsScale(4.0f)
                    .clientTrackingRange(10)
                    .build("bomb_slime")
    );

    public static final EntityType<WitchSlimeEntity> WITCH_SLIME = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "witch_slime"),
            EntityType.Builder.of(WitchSlimeEntity::new, MobCategory.MONSTER)
                    .sized(0.5202F, 0.5202F)
                    .eyeHeight(0.325F)
                    .spawnDimensionsScale(4.0F)
                    .clientTrackingRange(10)
                    .build("witch_slime")
    );

    public static final EntityType<EnderSlimeEntity> ENDER_SLIME = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "ender_slime"),
            EntityType.Builder.of(EnderSlimeEntity::new, MobCategory.MONSTER)
                    .sized(0.5202F, 1.0404F)       // 横幅 0.5202F, 高さ 1.0404F (縦2倍)
                    .eyeHeight(0.845F)              // 上部の目の位置に合わせた視線高さ
                    .spawnDimensionsScale(4.0F)     // Size 4 スポーン時の当たり判定倍率
                    .clientTrackingRange(10)        // クライアント同期の追跡距離
                    .build("ender_slime")
    );

    public static final EntityType<ThrownEnderSlimeBall> ENDER_SLIME_BALL = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "ender_slime_ball"),
            EntityType.Builder.<ThrownEnderSlimeBall>of(ThrownEnderSlimeBall::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build("ender_slime_ball")
    );

    public static final EntityType<StonecutterSlimeEntity> STONECUTTER_SLIME = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "stonecutter_slime"),
            EntityType.Builder.of(StonecutterSlimeEntity::new, MobCategory.MONSTER)
                    .sized(0.5202F, 0.5202F)
                    .eyeHeight(0.325F)
                    .spawnDimensionsScale(4.0F)
                    .clientTrackingRange(10)
                    .build("stonecutter_slime")
    );

    public static final EntityType<PufferfishSlimeEntity> PUFFERFISH_SLIME = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "pufferfish_slime"),
            EntityType.Builder.of(PufferfishSlimeEntity::new, MobCategory.MONSTER)
                    .sized(0.5202F, 0.5202F)
                    .eyeHeight(0.325F)
                    .spawnDimensionsScale(4.0F)
                    .clientTrackingRange(10)
                    .build("pufferfish_slime")
    );

    public static final EntityType<WitherSlimeEntity> WITHER_SLIME = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "wither_slime"),
            EntityType.Builder.of(WitherSlimeEntity::new, MobCategory.MONSTER)
                    .fireImmune()
                    .sized(0.5202F, 0.5202F)
                    .eyeHeight(0.325F)
                    .spawnDimensionsScale(4.0F)
                    .clientTrackingRange(10)
                    .build("wither_slime")
    );

    public static final EntityType<KingSlimeEntity> KING_SLIME = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "king_slime"),
            EntityType.Builder.of(KingSlimeEntity::new, MobCategory.MONSTER)
                    .sized(0.5202F, 0.5202F)
                    .eyeHeight(0.325F)
                    .spawnDimensionsScale(8.0F)
                    .clientTrackingRange(12)
                    .build("king_slime")
    );

    public static final EntityType<SlimeFieldEntity> SLIME_FIELD = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "slime_field"),
            EntityType.Builder.of(SlimeFieldEntity::new, MobCategory.MISC)
                    .sized(6.4F, 0.1F)
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build("slime_field")
    );

    public static final EntityType<SlimeArrowEntity> SLIME_ARROW = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "slime_arrow"),
            EntityType.Builder.<SlimeArrowEntity>of(SlimeArrowEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .clientTrackingRange(4)
                    .updateInterval(20)
                    .build("slime_arrow")
    );

    public static final EntityType<StickyTorchProjectileEntity> STICKY_TORCH_PROJECTILE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "sticky_torch_projectile"),
            EntityType.Builder.<StickyTorchProjectileEntity>of(StickyTorchProjectileEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build("sticky_torch_projectile")
    );

    public static final EntityType<SlimeBottleProjectileEntity> SLIME_BOTTLE_PROJECTILE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "slime_bottle_projectile"),
            EntityType.Builder.<SlimeBottleProjectileEntity>of(SlimeBottleProjectileEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build("slime_bottle_projectile")
    );

    public static final EntityType<SlimeSolventProjectileEntity> SLIME_SOLVENT_PROJECTILE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "slime_solvent_projectile"),
            EntityType.Builder.<SlimeSolventProjectileEntity>of(SlimeSolventProjectileEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build("slime_solvent_projectile")
    );

    public static final EntityType<EarthSlimeEntity> EARTH_SLIME = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "earth_slime"),
            EntityType.Builder.of(EarthSlimeEntity::new, MobCategory.MONSTER)
                    .sized(0.5202F, 0.5202F)
                    .eyeHeight(0.325F)
                    .spawnDimensionsScale(4.0F)
                    .clientTrackingRange(10)
                    .build("earth_slime")
    );

    public static final EntityType<EarthSpikeEntity> EARTH_SPIKE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "earth_spike"),
            EntityType.Builder.<EarthSpikeEntity>of(EarthSpikeEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.2F)
                    .clientTrackingRange(8)
                    .updateInterval(2)
                    .build("earth_spike")
    );

    public static final EntityType<LiquidOrbProjectile> LIQUID_ORB = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "liquid_orb"),
            EntityType.Builder.<LiquidOrbProjectile>of(LiquidOrbProjectile::new, MobCategory.MISC)
                    .sized(0.65F, 0.65F)
                    .clientTrackingRange(8)
                    .updateInterval(1) // 毎ティック同期して動きを完全に滑らかにする
                    .build()
    );

    public static final EntityType<ShockwaveBlockEntity> SHOCKWAVE_BLOCK = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "shockwave_block"),
            EntityType.Builder.<ShockwaveBlockEntity>of(ShockwaveBlockEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .build("shockwave_block")
    );

    public static final EntityType<EarthSlimeBallProjectile> EARTH_SLIME_BALL_PROJECTILE = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "earth_slime_ball_projectile"),
            EntityType.Builder.<EarthSlimeBallProjectile>of(EarthSlimeBallProjectile::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build()
    );

    public static final EntityType<EndCrystalSlimeEntity> END_CRYSTAL_SLIME = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "end_crystal_slime"),
            EntityType.Builder.of(EndCrystalSlimeEntity::new, MobCategory.MONSTER)
                    .sized(0.5202F, 0.5202F)
                    .eyeHeight(0.325F)
                    .spawnDimensionsScale(4.0F)
                    .clientTrackingRange(10)
                    .build("end_crystal_slime")
    );

    public static final EntityType<CloudSlimeEntity> CLOUD_SLIME = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "cloud_slime"),
            EntityType.Builder.of(CloudSlimeEntity::new, MobCategory.MONSTER)
                    .sized(0.5202F * 2.2F, 0.5202F * 0.62F)
                    .eyeHeight(0.20F)
                    .spawnDimensionsScale(4.0F)
                    .clientTrackingRange(10)
                    .build("cloud_slime")
    );

    public static final EntityType<ThrownCloudSlimeBallEntity> THROWN_CLOUD_SLIME_BALL = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "thrown_cloud_slime_ball"),
            EntityType.Builder.<ThrownCloudSlimeBallEntity>of(ThrownCloudSlimeBallEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build()
    );

    public static final EntityType<MiniSlimeRainCloudEntity> MINI_SLIME_RAIN_CLOUD = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "mini_slime_rain_cloud"),
            EntityType.Builder.<MiniSlimeRainCloudEntity>of(MiniSlimeRainCloudEntity::new, MobCategory.MISC)
                    .sized(1.0F, 0.35F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .build()
    );

    public static final EntityType<RisingCloudSlimeEntity> RISING_CLOUD_SLIME = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "rising_cloud_slime"),
            EntityType.Builder.<RisingCloudSlimeEntity>of(RisingCloudSlimeEntity::new, MobCategory.MISC)
                    .sized(0.98F, 0.98F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .build()
    );

    public static final EntityType<FarmlandSlimeEntity> FARMLAND_SLIME = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "farmland_slime"),
            EntityType.Builder.of(FarmlandSlimeEntity::new, MobCategory.MONSTER)
                    .sized(0.5202F, 0.5202F)
                    .eyeHeight(0.325F)
                    .spawnDimensionsScale(4.0F)
                    .clientTrackingRange(10)
                    .build("farmland_slime")
    );

    public static final EntityType<DjSlimeEntity> DJ_SLIME = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "dj_slime"),
            EntityType.Builder.of(DjSlimeEntity::new, MobCategory.MONSTER)
                    .sized(0.5202F, 0.5202F)
                    .eyeHeight(0.325F)
                    .spawnDimensionsScale(4.0F)
                    .clientTrackingRange(10)
                    .build("dj_slime")
    );

    public static final EntityType<MoonSlimeEntity> MOON_SLIME = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "moon_slime"),
            EntityType.Builder.of(MoonSlimeEntity::new, MobCategory.MONSTER)
                    .sized(0.5202F, 0.5202F)
                    .eyeHeight(0.325F)
                    .spawnDimensionsScale(4.0F)
                    .clientTrackingRange(10)
                    .build("moon_slime")
    );

    public static final EntityType<MoonBeamEntity> MOON_BEAM = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "moon_beam"),
            EntityType.Builder.<MoonBeamEntity>of(MoonBeamEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .build("moon_beam")
    );

    public static void registerModEntities() {
        SlimeAriseMod.LOGGER.info("Registering Mod Entities for " + SlimeAriseMod.MOD_ID);

        // モブの属性を Fabric API に登録
        FabricDefaultAttributeRegistry.register(BLAZE_SLIME, BlazeSlimeEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(RABBIT_SLIME, RabbitSlimeEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(BOMB_SLIME, BombSlimeEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(WITCH_SLIME, WitchSlimeEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(ENDER_SLIME, EnderSlimeEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(PUFFERFISH_SLIME, PufferfishSlimeEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(STONECUTTER_SLIME, StonecutterSlimeEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(WITHER_SLIME, WitherSlimeEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(KING_SLIME, KingSlimeEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(EARTH_SLIME, EarthSlimeEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(END_CRYSTAL_SLIME, EndCrystalSlimeEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(CLOUD_SLIME, CloudSlimeEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(FARMLAND_SLIME, FarmlandSlimeEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(DJ_SLIME, DjSlimeEntity.createAttributes());
        FabricDefaultAttributeRegistry.register(MOON_SLIME, MoonSlimeEntity.createAttributes());
    }
}