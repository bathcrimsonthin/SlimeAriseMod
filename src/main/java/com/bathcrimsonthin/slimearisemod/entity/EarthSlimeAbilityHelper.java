package com.bathcrimsonthin.slimearisemod.entity;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class EarthSlimeAbilityHelper {

    public static final TagKey<Block> TAG_CUSTOM_SOFT =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "earth_slime_soft_blocks"));
    public static final TagKey<Block> TAG_CUSTOM_HARD =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "earth_slime_hard_blocks"));
    public static final TagKey<Block> TAG_CUSTOM_BLACKLIST =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "earth_slime_artificial_blacklist"));

    private static final TagKey<Block> C_STONES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "stones"));
    private static final TagKey<Block> C_ORES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "ores"));
    private static final TagKey<Block> C_OBSIDIANS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "obsidians"));
    private static final TagKey<Block> C_SANDS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "sands"));
    private static final TagKey<Block> C_GRAVELS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "gravels"));
    private static final TagKey<Block> C_CONCRETES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "concretes"));
    private static final TagKey<Block> C_GLASS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "glass_blocks"));
    private static final TagKey<Block> C_BRICKS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "bricks"));

    public static boolean isArtificialOrConstructedBlock(BlockState state) {
        if (state.is(TAG_CUSTOM_BLACKLIST)) {
            return true;
        }
        if (state.is(BlockTags.PLANKS)
                || state.is(BlockTags.STONE_BRICKS)
                || state.is(BlockTags.TERRACOTTA)
                || state.is(BlockTags.WOOL)
                || state.is(BlockTags.WOOL_CARPETS)
                || state.is(BlockTags.SLABS)
                || state.is(BlockTags.STAIRS)
                || state.is(BlockTags.WALLS)
                || state.is(BlockTags.FENCES)
                || state.is(BlockTags.FENCE_GATES)
                || state.is(BlockTags.DOORS)
                || state.is(BlockTags.TRAPDOORS)
                || state.is(BlockTags.LEAVES)
                || state.is(C_CONCRETES)
                || state.is(C_GLASS)
                || state.is(C_BRICKS)) {
            return true;
        }
        return state.is(Blocks.COBBLESTONE)
                || state.is(Blocks.COBBLED_DEEPSLATE)
                || state.is(Blocks.MOSSY_COBBLESTONE)
                || state.is(Blocks.BRICKS)
                || state.is(Blocks.NETHER_BRICKS)
                || state.is(Blocks.RED_NETHER_BRICKS)
                || state.is(Blocks.QUARTZ_BLOCK)
                || state.is(Blocks.SMOOTH_QUARTZ)
                || state.is(Blocks.PURPUR_BLOCK)
                || state.is(Blocks.PRISMARINE_BRICKS);
    }

    public static boolean isSoftNaturalBlock(BlockState state) {
        if (state.is(TAG_CUSTOM_SOFT)) {
            return true;
        }
        if (isArtificialOrConstructedBlock(state)) {
            return false;
        }
        if (state.is(BlockTags.DIRT)
                || state.is(BlockTags.SAND)
                || state.is(BlockTags.SNOW)
                || state.is(C_SANDS)
                || state.is(C_GRAVELS)
                || state.is(Blocks.CLAY)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.MOSS_BLOCK)
                || state.is(Blocks.MOSS_CARPET)
                || state.is(Blocks.SOUL_SAND)
                || state.is(Blocks.SOUL_SOIL)
                || state.is(Blocks.FARMLAND)
                || state.is(Blocks.MUD)) {
            return true;
        }
        SoundType sound = state.getSoundType();
        return state.is(BlockTags.MINEABLE_WITH_SHOVEL)
                && (sound == SoundType.GRASS
                || sound == SoundType.GRAVEL
                || sound == SoundType.SAND
                || sound == SoundType.MUD
                || sound == SoundType.SNOW
                || sound == SoundType.MOSS
                || sound == SoundType.SOUL_SAND
                || sound == SoundType.SOUL_SOIL);
    }

    public static boolean isHardNaturalBlock(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.is(TAG_CUSTOM_HARD)) {
            return true;
        }
        if (isArtificialOrConstructedBlock(state)) {
            return false;
        }
        if (state.getDestroySpeed(level, pos) < 0.0F) {
            return false;
        }
        if (state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.BASE_STONE_NETHER)
                || state.is(BlockTags.LOGS)
                || state.is(C_STONES)
                || state.is(C_ORES)
                || state.is(C_OBSIDIANS)
                || state.is(BlockTags.COAL_ORES)
                || state.is(BlockTags.IRON_ORES)
                || state.is(BlockTags.COPPER_ORES)
                || state.is(BlockTags.GOLD_ORES)
                || state.is(BlockTags.REDSTONE_ORES)
                || state.is(BlockTags.LAPIS_ORES)
                || state.is(BlockTags.DIAMOND_ORES)
                || state.is(BlockTags.EMERALD_ORES)
                || state.is(Blocks.NETHER_QUARTZ_ORE)
                || state.is(Blocks.ANCIENT_DEBRIS)
                || state.is(Blocks.CALCITE)
                || state.is(Blocks.SMOOTH_BASALT)
                || state.is(Blocks.DRIPSTONE_BLOCK)
                || state.is(Blocks.OBSIDIAN)
                || state.is(Blocks.CRYING_OBSIDIAN)
                || state.is(Blocks.END_STONE)
                || state.is(Blocks.ICE)
                || state.is(Blocks.PACKED_ICE)
                || state.is(Blocks.BLUE_ICE)) {
            return true;
        }
        SoundType sound = state.getSoundType();
        return state.is(BlockTags.MINEABLE_WITH_PICKAXE)
                && (sound == SoundType.STONE
                || sound == SoundType.DEEPSLATE
                || sound == SoundType.TUFF
                || sound == SoundType.BASALT
                || sound == SoundType.NETHERRACK
                || sound == SoundType.CALCITE);
    }

    /**
     * スライムボールをブロックまたは液体に使用・命中させた際の能力発動処理
     */
    public static boolean triggerAtTarget(ServerLevel level, BlockPos hitPos, Direction hitFace, @Nullable LivingEntity owner) {
        FluidState hitFluid = level.getFluidState(hitPos);
        BlockPos adjacentPos = hitPos.relative(hitFace);
        FluidState adjFluid = level.getFluidState(adjacentPos);

        if (hitFluid.is(FluidTags.LAVA) || hitFluid.is(FluidTags.WATER)) {
            spawnManualLiquidOrb(level, hitPos, hitFluid.is(FluidTags.LAVA), owner);
            return true;
        }
        if (adjFluid.is(FluidTags.LAVA) || adjFluid.is(FluidTags.WATER)) {
            spawnManualLiquidOrb(level, adjacentPos, adjFluid.is(FluidTags.LAVA), owner);
            return true;
        }

        BlockState state = level.getBlockState(hitPos);

        if (isSoftNaturalBlock(state)) {
            triggerManualShockwave(level, hitPos, owner);
            return true;
        }

        if (isHardNaturalBlock(level, hitPos, state)) {
            triggerManual3x3Spikes(level, hitPos, hitFace, owner);
            return true;
        }

        return false;
    }

    /**
     * 3. 柔らかい自然ブロックから半径3ブロックのショックウェーブを発生させる
     */
    public static void triggerManualShockwave(ServerLevel level, BlockPos centerPos, @Nullable LivingEntity owner) {
        int maxRadius = 3;
        List<BlockPos> waveBlocks = new ArrayList<>();

        for (int dx = -maxRadius; dx <= maxRadius; dx++) {
            for (int dz = -maxRadius; dz <= maxRadius; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > maxRadius + 0.3D) {
                    continue;
                }
                BlockPos groundPos = findSoftSurfaceBlock(level, centerPos.offset(dx, 0, dz));
                if (groundPos != null) {
                    waveBlocks.add(groundPos);
                }
            }
        }

        if (waveBlocks.isEmpty()) {
            return;
        }

        level.playSound(null, centerPos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.55F, 1.05F);

        float damage = 5.0F;
        float knockback = 0.65F;
        float upwardLift = 0.52F;

        for (BlockPos groundPos : waveBlocks) {
            double dx = groundPos.getX() - centerPos.getX();
            double dz = groundPos.getZ() - centerPos.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);

            BlockState state = level.getBlockState(groundPos);
            int delayTicks = (int) Math.round(dist * 2.5D);

            ShockwaveBlockEntity waveBlock = new ShockwaveBlockEntity(
                    level,
                    groundPos.getX() + 0.5D,
                    groundPos.getY(),
                    groundPos.getZ() + 0.5D,
                    state,
                    Math.max(0, delayTicks),
                    damage,
                    knockback,
                    upwardLift,
                    owner
            );
            level.addFreshEntity(waveBlock);
        }
    }

    /**
     * 土の上に雪層(SNOW)や苔カーペット(MOSS_CARPET)等が乗っている場合は、
     * 下の土がそれらを突き抜けて浮き上がらないよう最表面のブロックを優先して取得する
     */
    @Nullable
    private static BlockPos findSoftSurfaceBlock(ServerLevel level, BlockPos basePos) {
        for (int dy = 1; dy >= -2; dy--) {
            BlockPos check = basePos.above(dy);
            BlockState state = level.getBlockState(check);
            if (state.isAir() || !isSoftNaturalBlock(state)) {
                continue;
            }

            BlockState aboveState = level.getBlockState(check.above());
            if (!aboveState.isAir()
                    && (aboveState.is(Blocks.SNOW)
                    || aboveState.is(Blocks.MOSS_CARPET)
                    || !aboveState.getCollisionShape(level, check.above()).isEmpty())) {
                continue;
            }

            if (state.isSolidRender(level, check) || state.is(Blocks.SNOW) || state.is(Blocks.MOSS_CARPET)) {
                return check;
            }
        }
        return null;
    }

    /**
     * 4. 固い自然ブロックから命中面基準で 3x3 のトゲを一斉に生やす
     */
    public static void triggerManual3x3Spikes(ServerLevel level, BlockPos centerBlockPos, Direction face, @Nullable LivingEntity owner) {
        Direction axis1;
        Direction axis2;
        if (face.getAxis() == Direction.Axis.Y) {
            axis1 = Direction.EAST;
            axis2 = Direction.SOUTH;
        } else if (face.getAxis() == Direction.Axis.X) {
            axis1 = Direction.UP;
            axis2 = Direction.SOUTH;
        } else {
            axis1 = Direction.UP;
            axis2 = Direction.EAST;
        }

        int index = 0;
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                BlockPos baseBlockPos = centerBlockPos.relative(axis1, a).relative(axis2, b);
                BlockState baseState = level.getBlockState(baseBlockPos);

                if (!isHardNaturalBlock(level, baseBlockPos, baseState)) {
                    continue;
                }
                BlockPos spawnBlockPos = baseBlockPos.relative(face);
                if (level.getBlockState(spawnBlockPos).isSolidRender(level, spawnBlockPos)) {
                    continue;
                }

                double sx = spawnBlockPos.getX() + 0.5D;
                double sy = (face == Direction.UP) ? spawnBlockPos.getY() : spawnBlockPos.getY() + 0.15D;
                double sz = spawnBlockPos.getZ() + 0.5D;

                int delay = (a == 0 && b == 0) ? 0 : 2 + (index % 3);
                EarthSpikeEntity spike = new EarthSpikeEntity(
                        level,
                        sx, sy, sz,
                        face,
                        baseState,
                        delay,
                        owner
                );
                level.addFreshEntity(spike);
                index++;
            }
        }
    }

    /**
     * 5. 水/溶岩からオーブを浮上させる
     */
    public static void spawnManualLiquidOrb(ServerLevel level, BlockPos liquidPos, boolean isLava, @Nullable LivingEntity owner) {
        level.playSound(null, liquidPos, isLava ? SoundEvents.BUCKET_FILL_LAVA : SoundEvents.BUCKET_FILL,
                SoundSource.PLAYERS, 1.0F, 0.9F);

        LiquidOrbProjectile orb = new LiquidOrbProjectile(
                level,
                owner,
                null,
                liquidPos.getX() + 0.5D,
                liquidPos.getY() + 0.55D,
                liquidPos.getZ() + 0.5D,
                isLava
        );
        orb.setPunchLaunchable(true);
        level.addFreshEntity(orb);
    }
}