package com.bathcrimsonthin.slimearisemod.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.BambooSaplingBlock;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class SlimeRainHelper {

    private SlimeRainHelper() {
    }

    /**
     * 水に弱いモブ（エンダーマン、ブレイズ、ストライダー、スノウゴーレム、ブレイズスライム等）か判定
     */
    public static boolean isSensitiveToSlimeRain(LivingEntity entity) {
        if (entity.isSensitiveToWater()) {
            return true;
        }
        String className = entity.getClass().getSimpleName();
        return className.equals("BlazeSlimeEntity");
    }

    /**
     * 雨エリア内のエンティティへ移動速度低下とダメージ（通常ダメージ + 水に弱いモブ特攻）を適用する
     */
    public static void applyRainEffectsToEntities(
            ServerLevel level,
            AABB rainBox,
            @Nullable Entity sourceEntity,
            int slownessAmplifier,
            float baseDamage,
            float bonusDamage,
            boolean applyDamage
    ) {
        List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class, rainBox,
                e -> e != sourceEntity
                        && e.isAlive()
                        && !(e instanceof CloudSlimeEntity)
                        && (sourceEntity == null || !AlliedSlimeHelper.shouldProtectTarget(sourceEntity, e)));

        for (LivingEntity victim : victims) {
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, slownessAmplifier, false, true));

            if (applyDamage) {
                boolean weakToWater = isSensitiveToSlimeRain(victim);
                float totalDamage = baseDamage + (weakToWater ? bonusDamage : 0.0F);
                if (totalDamage > 0.0F) {
                    DamageSource src = (sourceEntity != null)
                            ? level.damageSources().mobAttack((LivingEntity) sourceEntity)
                            : level.damageSources().drown();
                    victim.hurt(src, totalDamage);
                }
            }
        }
    }

    /**
     * 骨粉効果を与える対象の「農作物」かどうかを判定する（草ブロック・苔・花などは除外）
     */
    private static boolean isTargetCrop(Block block) {
        return block instanceof CropBlock
                || block instanceof StemBlock
                || block instanceof SweetBerryBushBlock
                || block instanceof CocoaBlock
                || block instanceof BambooStalkBlock
                || block instanceof BambooSaplingBlock;
    }

    /**
     * 雨の下にある耕地を湿らせ、農作物の成長を少しだけ早める（雲スライムブロック用）
     */
    public static void boostCropGrowthUnderRain(ServerLevel level, BlockPos cloudPos, int maxDropDistance) {
        for (int dy = 1; dy <= maxDropDistance; dy++) {
            BlockPos targetPos = cloudPos.below(dy);
            BlockState state = level.getBlockState(targetPos);

            if (state.isAir()) {
                continue;
            }

            // 耕地なら最大水分(7)まで潤す
            if (state.getBlock() instanceof FarmBlock) {
                int moisture = state.getValue(FarmBlock.MOISTURE);
                if (moisture < FarmBlock.MAX_MOISTURE) {
                    level.setBlock(targetPos, state.setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE), 2);
                }
                break;
            }

            // 農作物のみ成長を少しだけ促進する（18%の確率で1段階進める）
            Block block = state.getBlock();
            if (isTargetCrop(block) && block instanceof BonemealableBlock growable) {
                if (level.random.nextFloat() < 0.18F
                        && growable.isValidBonemealTarget(level, targetPos, state)
                        && growable.isBonemealSuccess(level, level.random, targetPos, state)) {
                    growable.performBonemeal(level, level.random, targetPos, state);
                }
                continue;
            }

            // 不透過ブロックに当たったら雨はそこで遮られる
            if (state.isSolidRender(level, targetPos)) {
                break;
            }
        }
    }
}