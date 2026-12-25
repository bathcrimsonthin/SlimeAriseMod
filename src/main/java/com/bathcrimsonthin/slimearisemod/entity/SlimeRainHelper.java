package com.bathcrimsonthin.slimearisemod.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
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
     * 雲の底面(topY)から対象位置(bottomY)までの間に、当たり判定のあるブロックまたは液体が存在するか判定する
     */
    public static boolean isBlockedByCover(ServerLevel level, double x, double topY, double z, double bottomY) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        int startY = Mth.floor(topY);
        int endY = Mth.floor(bottomY);

        if (startY < endY) {
            return false;
        }

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = startY; y >= endY; y--) {
            pos.set(bx, y, bz);
            BlockState state = level.getBlockState(pos);
            if (!state.getFluidState().isEmpty()) {
                return true;
            }
            if (!state.getCollisionShape(level, pos).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /**
     * 上半身の両方の防具を装備しているか判定する
     */
    private static boolean hasUpperBodyArmor(LivingEntity entity) {
        return !entity.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                && !entity.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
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
        double cloudBottomY = rainBox.maxY;

        List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class, rainBox,
                e -> e != sourceEntity
                        && e.isAlive()
                        && !(e instanceof CloudSlimeEntity)
                        && (sourceEntity == null || !AlliedSlimeHelper.shouldProtectTarget(sourceEntity, e)));

        for (LivingEntity victim : victims) {
            // 雲から対象エンティティの頭頂・目線までの間にブロックまたは液体があれば雨を遮断
            double targetCheckY = Math.max(victim.getEyeY(), victim.getBoundingBox().maxY - 0.1D);
            if (isBlockedByCover(level, victim.getX(), cloudBottomY, victim.getZ(), targetCheckY)) {
                continue;
            }

            // 上半身の防具（ヘルメットまたはチェストプレート）を着けている場合は移動速度低下レベル -1
            int effectiveSlownessAmp = hasUpperBodyArmor(victim)
                    ? slownessAmplifier - 1
                    : slownessAmplifier;

            if (effectiveSlownessAmp >= 0) {
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, effectiveSlownessAmp, false, true));
            }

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
     * 雨の下にある耕地を湿らせ、農作物をゲーム内約1日（24,000 tick）かけて完全成長させるペースで促進する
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

            // 10 tickごとの呼び出しに対して 0.3% (0.003F) の確率で1段階だけ成長（平均約3,333 tick/段階 ≒ 7段階で1日）
            Block block = state.getBlock();
            if (isTargetCrop(block) && block instanceof BonemealableBlock growable) {
                if (level.random.nextFloat() < 0.003F
                        && growable.isValidBonemealTarget(level, targetPos, state)) {
                    advanceCropByOneStage(level, targetPos, state, growable);
                }
                continue;
            }

            // 不透過ブロックに当たったら雨はそこで遮られる
            if (state.isSolidRender(level, targetPos)) {
                break;
            }
        }
    }

    /**
     * 骨粉のように一気に複数段階飛ばさず、確実に1段階だけ成長させる
     */
    private static void advanceCropByOneStage(ServerLevel level, BlockPos pos, BlockState state, BonemealableBlock growable) {
        if (state.getBlock() instanceof CropBlock crop) {
            int age = crop.getAge(state);
            int maxAge = crop.getMaxAge();
            if (age < maxAge) {
                level.setBlock(pos, crop.getStateForAge(age + 1), 2);
            }
            return;
        }

        if (state.getBlock() instanceof StemBlock && state.hasProperty(StemBlock.AGE)) {
            int age = state.getValue(StemBlock.AGE);
            if (age < StemBlock.MAX_AGE) {
                level.setBlock(pos, state.setValue(StemBlock.AGE, age + 1), 2);
            }
            return;
        }

        if (state.getBlock() instanceof SweetBerryBushBlock && state.hasProperty(SweetBerryBushBlock.AGE)) {
            int age = state.getValue(SweetBerryBushBlock.AGE);
            if (age < SweetBerryBushBlock.MAX_AGE) {
                level.setBlock(pos, state.setValue(SweetBerryBushBlock.AGE, age + 1), 2);
            }
            return;
        }

        if (state.getBlock() instanceof CocoaBlock && state.hasProperty(CocoaBlock.AGE)) {
            int age = state.getValue(CocoaBlock.AGE);
            if (age < CocoaBlock.MAX_AGE) {
                level.setBlock(pos, state.setValue(CocoaBlock.AGE, age + 1), 2);
            }
            return;
        }

        for (var prop : state.getProperties()) {
            if (prop instanceof IntegerProperty intProp && prop.getName().equals("age")) {
                int current = state.getValue(intProp);
                int max = intProp.getPossibleValues().stream().max(Integer::compareTo).orElse(current);
                if (current < max) {
                    level.setBlock(pos, state.setValue(intProp, current + 1), 2);
                }
                return;
            }
        }

        if (growable.isBonemealSuccess(level, level.random, pos, state)) {
            growable.performBonemeal(level, level.random, pos, state);
        }
    }
}