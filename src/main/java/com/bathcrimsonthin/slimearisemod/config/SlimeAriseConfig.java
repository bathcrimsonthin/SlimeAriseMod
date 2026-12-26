package com.bathcrimsonthin.slimearisemod.config;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class SlimeAriseConfig {

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve(SlimeAriseMod.MOD_ID + ".json");

    private static SlimeAriseConfig instance = new SlimeAriseConfig();

    // --- 1. ディメンション別の湧き方モード ---

    public enum OverworldSpawnMode {
        DARK_EVERYWHERE,
        VANILLA,
        DISABLED
    }

    public enum NetherSpawnMode {
        BIOME_AND_FORTRESS,
        MAGMA_CUBE_LIKE,
        DISABLED
    }

    public enum EndSpawnMode {
        ENABLED,
        DISABLED
    }

    public enum PufferfishSlimeAttackMode {
        INDISCRIMINATE,
        EXCLUDE_EXPLOSIVE,
        NO_MOBS
    }

    public String _comment_modes = "overworldSpawnMode: DARK_EVERYWHERE / VANILLA / DISABLED | netherSpawnMode: BIOME_AND_FORTRESS / MAGMA_CUBE_LIKE / DISABLED | endSpawnMode: ENABLED / DISABLED";
    public OverworldSpawnMode overworldSpawnMode = OverworldSpawnMode.DARK_EVERYWHERE;
    public NetherSpawnMode netherSpawnMode = NetherSpawnMode.BIOME_AND_FORTRESS;
    public EndSpawnMode endSpawnMode = EndSpawnMode.ENABLED;

    // --- 2. 全体倍率・環境・バイオーム制限 ---

    public double globalSpawnWeightScale = 0.75D;
    public int overworldMinY = -64;
    public int overworldMaxY = 320;
    public int darkSpawnMaxLightLevel = 0;

    public List<String> allowedOverworldDimensions = new ArrayList<>(List.of(
            "minecraft:overworld"
    ));

    public List<String> blacklistedBiomes = new ArrayList<>(List.of(
            "minecraft:mushroom_fields",
            "minecraft:deep_dark"
    ));

    public List<String> whitelistedOverworldBiomes = new ArrayList<>();

    // --- 3. 中サイズスライムのスタッキング（段積み）設定 ---

    public StackingSettings stacking = new StackingSettings();

    public static class StackingSettings {
        public double stackSpawnChance = 0.15D;
        public Double additionalStackChance = 0.22D;
        public int minStackCount = 2;
        public int maxStackCount = 3;
        public int stackSlimeSize = 2;
    }

    // --- 4. Mod固有ギミックのON/OFF・挙動設定 ---

    public BehaviorSettings behavior = new BehaviorSettings();

    public static class BehaviorSettings {
        /** エンダースライムがブロックを持ち去り・設置するか */
        public boolean allowEnderSlimeBlockGriefing = true;

        /** エンドクリスタルスライムの爆発が地形（ブロック）を破壊するか */
        public boolean allowEndCrystalSlimeBlockGriefing = true;

        public String _comment_pufferfishAttackMode = "pufferfishSlimeAttackMode: INDISCRIMINATE / EXCLUDE_EXPLOSIVE / NO_MOBS";
        /** フグスライムの対モブ攻撃モード */
        public PufferfishSlimeAttackMode pufferfishSlimeAttackMode = PufferfishSlimeAttackMode.EXCLUDE_EXPLOSIVE;

        /** 地球スライムが命中した飛翔体を吸収し、数秒後にオーバーワールド上空から降らせるか */
        public boolean allowEarthSlimeSkyfallLink = true;

        /** 地球スライムの飛翔体転移までの遅延ティック（デフォルト 8 = 0.4秒） */
        public int earthSlimeSkyfallDelayTicks = 8;

        /** 地球スライムが周囲の地形（土/石/液体）に応じた特殊攻撃を行うか */
        public boolean allowEarthSlimeEnvironmentAttacks = true;

        /** 耕地スライムが育ちきったポテトをつまみ食い収穫＆植え直しするか */
        public boolean allowFarmlandSlimeNibbleReplant = true;

        /** 耕地スライムが周囲の耕地の湿潤維持と踏み荒らし防止効果（土壌の加護）を付与するか */
        public boolean allowFarmlandSlimeSoilProtection = true;

        /** DJスライムが音楽による範囲バフ（敵味方無差別）を付与するか */
        public boolean allowDjSlimeMusicAura = true;
    }

    // --- 5. スライム種類別の湧き率（weight=0 で個別無効化） ---

    public String _comment_spawns = "Setting weight to 0 will disable spawning of that specific slime.";
    public OverworldSpawns overworld = new OverworldSpawns();
    public NetherBiomeSpawns netherBiomeAndFortress = new NetherBiomeSpawns();
    public NetherMagmaCubeLikeSpawns netherMagmaCubeLike = new NetherMagmaCubeLikeSpawns();
    public EndSpawns end = new EndSpawns();

    public static class SpawnEntry {
        public int weight;
        public int minGroupSize;
        public int maxGroupSize;

        public SpawnEntry() {
        }

        public SpawnEntry(int weight, int minGroupSize, int maxGroupSize) {
            this.weight = weight;
            this.minGroupSize = minGroupSize;
            this.maxGroupSize = maxGroupSize;
        }
    }

    public static class OverworldSpawns {
        // 基本スライム群：均等な重み(70)で2〜5匹のグループとして出現
        public SpawnEntry vanillaSlime = new SpawnEntry(70, 2, 5);
        public SpawnEntry stonecutterSlime = new SpawnEntry(70, 2, 5);
        public SpawnEntry pufferfishSlime = new SpawnEntry(70, 2, 5);
        public SpawnEntry rabbitSlime = new SpawnEntry(70, 2, 5);
        public SpawnEntry bombSlime = new SpawnEntry(70, 2, 5);
        public SpawnEntry cloudSlime = new SpawnEntry(70, 2, 5);
        public SpawnEntry farmlandSlime = new SpawnEntry(70, 2, 5);

        // ややレア枠：重み(35)で2〜4匹のグループとして出現
        public SpawnEntry witchSlime = new SpawnEntry(35, 2, 4);
        public SpawnEntry enderSlime = new SpawnEntry(35, 2, 4);
        public SpawnEntry earthSlime = new SpawnEntry(35, 2, 4);
        public SpawnEntry moonSlime = new SpawnEntry(35, 2, 4);

        // レア枠（周囲にスライムを連れて出現）：重み(20)で1匹ずつ出現
        public SpawnEntry djSlime = new SpawnEntry(20, 1, 1);
    }

    public static class NetherBiomeSpawns {
        public SpawnEntry blazeSlimeNetherWastes = new SpawnEntry(35, 2, 4);
        public SpawnEntry blazeSlimeBasaltDeltas = new SpawnEntry(35, 2, 4);
        public SpawnEntry blazeSlimeCrimsonForest = new SpawnEntry(12, 2, 3);
        public SpawnEntry blazeSlimeFortress = new SpawnEntry(12, 2, 3);
        public SpawnEntry witherSlimeSoulSandValley = new SpawnEntry(30, 2, 4);
        public SpawnEntry witherSlimeFortress = new SpawnEntry(12, 2, 4);
        public SpawnEntry enderSlimeWarpedForest = new SpawnEntry(3, 2, 4);
        public SpawnEntry earthSlimeNether = new SpawnEntry(5, 1, 3);
    }

    public static class NetherMagmaCubeLikeSpawns {
        public SpawnEntry blazeSlime = new SpawnEntry(18, 2, 4);
        public SpawnEntry witherSlime = new SpawnEntry(12, 2, 4);
        public SpawnEntry enderSlime = new SpawnEntry(6, 2, 4);
        public SpawnEntry earthSlime = new SpawnEntry(4, 1, 3);
    }

    public static class EndSpawns {
        public SpawnEntry enderSlime = new SpawnEntry(12, 3, 5);
        public SpawnEntry endCrystalSlime = new SpawnEntry(15, 2, 3);
    }

    // --- 読み込み・保存・バリデーション ---

    public static SlimeAriseConfig get() {
        return instance;
    }

    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH, StandardCharsets.UTF_8)) {
                SlimeAriseConfig loaded = GSON.fromJson(reader, SlimeAriseConfig.class);
                if (loaded != null) {
                    instance = loaded;
                }
            } catch (IOException | JsonParseException e) {
                SlimeAriseMod.LOGGER.error("Failed to load config file {}, using defaults.", CONFIG_PATH, e);
                instance = new SlimeAriseConfig();
            }
        } else {
            instance = new SlimeAriseConfig();
        }

        instance.sanitize();
        save();
    }

    public static void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH, StandardCharsets.UTF_8)) {
                GSON.toJson(instance, writer);
            }
        } catch (IOException e) {
            SlimeAriseMod.LOGGER.error("Failed to save config file {}", CONFIG_PATH, e);
        }
    }

    private void sanitize() {
        if (overworldSpawnMode == null) overworldSpawnMode = OverworldSpawnMode.DARK_EVERYWHERE;
        if (netherSpawnMode == null) netherSpawnMode = NetherSpawnMode.BIOME_AND_FORTRESS;
        if (endSpawnMode == null) endSpawnMode = EndSpawnMode.ENABLED;

        if (globalSpawnWeightScale < 0.0D) globalSpawnWeightScale = 0.0D;
        if (overworldMinY > overworldMaxY) {
            int tmp = overworldMinY;
            overworldMinY = overworldMaxY;
            overworldMaxY = tmp;
        }
        darkSpawnMaxLightLevel = Math.max(0, Math.min(15, darkSpawnMaxLightLevel));

        if (allowedOverworldDimensions == null) allowedOverworldDimensions = new ArrayList<>();
        if (blacklistedBiomes == null) blacklistedBiomes = new ArrayList<>();
        if (whitelistedOverworldBiomes == null) whitelistedOverworldBiomes = new ArrayList<>();

        if (stacking == null) stacking = new StackingSettings();
        stacking.stackSpawnChance = Math.max(0.0D, Math.min(1.0D, stacking.stackSpawnChance));
        if (stacking.additionalStackChance == null) {
            stacking.additionalStackChance = 0.22D;
        }
        stacking.additionalStackChance = Math.max(0.0D, Math.min(1.0D, stacking.additionalStackChance));
        stacking.minStackCount = Math.max(2, stacking.minStackCount);
        stacking.maxStackCount = Math.max(stacking.minStackCount, stacking.maxStackCount);
        stacking.stackSlimeSize = Math.max(1, stacking.stackSlimeSize);

        if (behavior == null) behavior = new BehaviorSettings();
        if (behavior.pufferfishSlimeAttackMode == null) {
            behavior.pufferfishSlimeAttackMode = PufferfishSlimeAttackMode.EXCLUDE_EXPLOSIVE;
        }
        behavior.earthSlimeSkyfallDelayTicks = Math.max(8, Math.min(200, behavior.earthSlimeSkyfallDelayTicks));

        if (overworld == null) overworld = new OverworldSpawns();
        if (overworld.earthSlime == null) overworld.earthSlime = new SpawnEntry(35, 2, 4);
        if (overworld.moonSlime == null) overworld.moonSlime = new SpawnEntry(35, 2, 4);
        if (overworld.cloudSlime == null) overworld.cloudSlime = new SpawnEntry(70, 2, 5);
        if (overworld.farmlandSlime == null) overworld.farmlandSlime = new SpawnEntry(70, 2, 5);
        if (overworld.djSlime == null) overworld.djSlime = new SpawnEntry(20, 1, 1);

        if (netherBiomeAndFortress == null) netherBiomeAndFortress = new NetherBiomeSpawns();
        if (netherBiomeAndFortress.earthSlimeNether == null) netherBiomeAndFortress.earthSlimeNether = new SpawnEntry(5, 1, 3);

        if (netherMagmaCubeLike == null) netherMagmaCubeLike = new NetherMagmaCubeLikeSpawns();
        if (netherMagmaCubeLike.earthSlime == null) netherMagmaCubeLike.earthSlime = new SpawnEntry(4, 1, 3);

        if (end == null) end = new EndSpawns();
        if (end.enderSlime == null) end.enderSlime = new SpawnEntry(12, 3, 5);
        if (end.endCrystalSlime == null) end.endCrystalSlime = new SpawnEntry(15, 2, 3);
    }
}