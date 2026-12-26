package com.bathcrimsonthin.slimearisemod.item;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import com.bathcrimsonthin.slimearisemod.block.ModBlocks;
import com.bathcrimsonthin.slimearisemod.entity.ModEntities;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.DispenserBlock;

public class ModItems {
    // アイテム登録用ヘルパーメソッド
    private static Item registerItem(String name, Item item) {
        return Registry.register(
                BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, name),
                item
        );
    }

    // アイテムの定義
    public static final Item BLAZE_SLIME_BALL = registerItem(
            "blaze_slime_ball", new BlazeSlimeBallItem(new Item.Properties().food(
                    new FoodProperties.Builder()
                            .nutrition(0)
                            .saturationModifier(0)
                            .alwaysEdible()
                            .build()
            )));

    public static final Item WITCH_SLIME_BALL = registerItem(
            "witch_slime_ball", new WitchSlimeBallItem(new Item.Properties()));

    public static final Item ENDER_SLIME_BALL = registerItem(
            "ender_slime_ball",
            new EnderSlimeBallItem(new Item.Properties())
    );

    public static final Item WITHER_SLIME_BALL = registerItem(
            "wither_slime_ball",
            new WitherSlimeBallItem(new Item.Properties())
    );

    public static final Item SLIMY_CROWN = registerItem(
            "slimy_crown",
            new SlimyCrownItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE))
    );

    public static final Item SLIMY_SWORD = registerItem(
            "slimy_sword",
            new SlimySwordItem(
                    new Item.Properties()
                            .rarity(Rarity.EPIC)
                            .attributes(SwordItem.createAttributes(SlimySwordItem.SLIMY_TIER, 6, -2.4F))
                            .fireResistant() // ドロップ時に燃えがち
            )
    );

    public static final Item SLIME_GUMMY = registerItem(
            "slime_gummy",
            new SlimeGummyItem(new Item.Properties().food(SlimeGummyItem.SLIME_GUMMY_FOOD))
    );

    public static final Item SLIME_PUDDING = registerItem(
            "slime_pudding",
            new SlimePuddingItem(
                    new Item.Properties()
                            .food(SlimePuddingItem.SLIME_PUDDING_FOOD)
            )
    );

    public static final Item SLIME_ARROW = registerItem(
            "slime_arrow",
            new SlimeArrowItem(new Item.Properties())
    );

    public static final Item STICKY_TORCH = registerItem(
            "sticky_torch",
            new StickyTorchItem(ModBlocks.STICKY_TORCH, new Item.Properties())
    );

    public static final Item SLIME_BOTTLE = registerItem(
            "slime_bottle",
            new SlimeBottleItem(new Item.Properties().stacksTo(16))
    );

    public static final Item SLIME_SOLVENT = registerItem(
            "slime_solvent",
            new SlimeSolventItem(new Item.Properties().stacksTo(16))
    );

    public static final Item EARTH_SLIME_BALL = registerItem("earth_slime_ball",
            new EarthSlimeBallItem(new Item.Properties()));

    public static final Item PSEUDO_CELESTIAL_SPHERE = registerItem("pseudo_celestial_sphere",
            new PseudoCelestialSphereItem(new Item.Properties()));

    public static final Item BLAZE_SLIME_SPAWN_EGG = registerItem(
            "blaze_slime_spawn_egg",
            new SpawnEggItem(ModEntities.BLAZE_SLIME,
                    0xF6B201, // ブレイズの黄金色
                    0xB83208, // 炎・溶岩の赤橙
                    new Item.Properties())
    );

    public static final Item RABBIT_SLIME_SPAWN_EGG = registerItem(
            "rabbit_slime_spawn_egg",
            new SpawnEggItem(ModEntities.RABBIT_SLIME,
                    0x84C878, // スライムグリーン
                    0xF5F5F5, // 白ウサギの耳色
                    new Item.Properties())
    );

    public static final Item BOMB_SLIME_SPAWN_EGG = registerItem(
            "bomb_slime_spawn_egg",
            new SpawnEggItem(ModEntities.BOMB_SLIME,
                    0x63AD58, // スライムグリーン
                    0x1D1D1D, // 内部爆弾の黒色
                    new Item.Properties())
    );

    public static final Item WITCH_SLIME_SPAWN_EGG = registerItem(
            "witch_slime_spawn_egg",
            new SpawnEggItem(ModEntities.WITCH_SLIME,
                    0xEFEFEF, // 薬瓶・ローブ襟の白
                    0x6E2B8A, // ウィッチの魔法紫
                    new Item.Properties())
    );

    public static final Item ENDER_SLIME_SPAWN_EGG = registerItem(
            "ender_slime_spawn_egg",
            new SpawnEggItem(ModEntities.ENDER_SLIME,
                    0x161616, // エンダーマンの漆黒
                    0xCC00FA, // エンダーアイの紫
                    new Item.Properties())
    );

    public static final Item PUFFERFISH_SLIME_SPAWN_EGG = registerItem(
            "pufferfish_slime_spawn_egg",
            new SpawnEggItem(ModEntities.PUFFERFISH_SLIME,
                    0x7ECF7D, // スライムグリーン
                    0xF3D049, // フグのレモンイエロー
                    new Item.Properties())
    );

    public static final Item STONECUTTER_SLIME_SPAWN_EGG = registerItem(
            "stonecutter_slime_spawn_egg",
            new SpawnEggItem(ModEntities.STONECUTTER_SLIME,
                    0x7A7979, // 石切り台の石色
                    0x9E5B32, // 台座の木材ブラウン
                    new Item.Properties())
    );

    public static final Item WITHER_SLIME_SPAWN_EGG = registerItem(
            "wither_slime_spawn_egg",
            new SpawnEggItem(ModEntities.WITHER_SLIME,
                    0x4F7A82, // ウィザー外殻の青灰色
                    0x1C1C1C, // 肋骨アーマーの黒色
                    new Item.Properties())
    );

    public static final Item KING_SLIME_SPAWN_EGG = registerItem(
            "king_slime_spawn_egg",
            new SpawnEggItem(ModEntities.KING_SLIME,
                    0x51A03E, // スライムグリーン
                    0xF5C724, // 王冠のゴールド
                    new Item.Properties())
    );

    public static final Item EARTH_SLIME_SPAWN_EGG = registerItem(
            "earth_slime_spawn_egg",
            new SpawnEggItem(ModEntities.EARTH_SLIME,
                    0x2E74E6, // 地球の海ブルー
                    0x3CA84B, // 大陸のグリーン
                    new Item.Properties())
    );

    public static final Item END_CRYSTAL_SLIME_SPAWN_EGG = registerItem(
            "end_crystal_slime_spawn_egg",
            new SpawnEggItem(ModEntities.END_CRYSTAL_SLIME,
                    0x6E7378, // 鉄グレー
                    0xD946EF, // エンドクリスタルのマゼンタ
                    new Item.Properties())
    );

    public static final Item CLOUD_SLIME_SPAWN_EGG = registerItem(
            "cloud_slime_spawn_egg",
            new SpawnEggItem(ModEntities.CLOUD_SLIME,
                    0xC4E3BA, // ベース：淡い緑
                    0xFFFFFF, // 斑点：純白の雲
                    new Item.Properties())
    );

    public static final Item CLOUD_SLIME_BALL = registerItem("cloud_slime_ball",
            new CloudSlimeBallItem(new Item.Properties()));

    public static final Item CLOUD_SLIME_BLOCK = registerItem(
            "cloud_slime_block",
            new BlockItem(ModBlocks.CLOUD_SLIME_BLOCK, new Item.Properties())
    );

    public static final Item FARMLAND_SLIME_SPAWN_EGG = registerItem(
            "farmland_slime_spawn_egg",
            new SpawnEggItem(ModEntities.FARMLAND_SLIME,
                    0x593D29, // 湿潤耕地のダークブラウン
                    0x4B9E34, // ポテト葉のグリーン
                    new Item.Properties())
    );

    public static final Item BLAZE_CURRY_BREAD = registerItem(
            "blaze_curry_bread",
            new BlazeCurryBreadItem(new Item.Properties()
                    .food(BlazeCurryBreadItem.BLAZE_CURRY_BREAD_FOOD)
                    .stacksTo(16)
                    .rarity(Rarity.UNCOMMON))
    );

    public static final Item DJ_SLIME_SPAWN_EGG = registerItem(
            "dj_slime_spawn_egg",
            new SpawnEggItem(ModEntities.DJ_SLIME,
                    0x51A03E, // スライムグリーン
                    0x6E4226, // ジュークボックスのブラウン
                    new Item.Properties())
    );

    public static final Item DOWSING_SLIME = registerItem("dowsing_slime",
            new DowsingSlimeItem(new Item.Properties().durability(64)));

    public static final Item MOON_SLIME_SPAWN_EGG = registerItem("moon_slime_spawn_egg",
            new SpawnEggItem(ModEntities.MOON_SLIME, 0x141A33, 0xDCE6FF, new Item.Properties()));

    public static final Item MOON_SLIME_BALL = registerItem("moon_slime_ball",
            new MoonSlimeBallItem(new Item.Properties()));

    public static final Item HOWLING_HORN = registerItem("howling_horn",
            new HowlingHornItem(new Item.Properties().stacksTo(1)));

    // 初期化メソッド(onInitializeから呼ぶ)
    public static void registerModItems() {
        SlimeAriseMod.LOGGER.info("Registering Mod Items for " + SlimeAriseMod.MOD_ID);

        DispenserBlock.registerProjectileBehavior(ModItems.SLIME_ARROW);
        DispenserBlock.registerProjectileBehavior(ModItems.STICKY_TORCH);
        DispenserBlock.registerProjectileBehavior(ModItems.SLIME_BOTTLE);
        DispenserBlock.registerProjectileBehavior(ModItems.SLIME_SOLVENT);
    }
}