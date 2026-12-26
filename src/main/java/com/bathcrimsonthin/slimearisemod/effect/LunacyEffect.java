package com.bathcrimsonthin.slimearisemod.effect;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.npc.AbstractVillager;

import java.util.List;

public class LunacyEffect extends MobEffect {

    private static final SoundEvent[] HALLUCINATION_SOUNDS = new SoundEvent[]{
            SoundEvents.CREEPER_PRIMED,
            SoundEvents.ENDERMAN_STARE,
            SoundEvents.ENDERMAN_SCREAM,
            SoundEvents.ZOMBIE_AMBIENT,
            SoundEvents.SKELETON_SHOOT,
            SoundEvents.TNT_PRIMED,
            SoundEvents.WOLF_HOWL,
            SoundEvents.AMETHYST_BLOCK_CHIME,
            SoundEvents.BELL_RESONATE
    };

    public LunacyEffect(MobEffectCategory category, int color) {
        super(category, color);
    }

    /**
     * エンティティが「月の光」を浴びているか判定する
     * 条件：夜間 + 新月ではない + 空が見える
     */
    public static boolean isInMoonlight(LivingEntity entity) {
        var level = entity.level();
        if (level.isDay()) {
            return false;
        }
        if (level.getMoonPhase() == 4) { // 新月
            return false;
        }
        return level.canSeeSky(entity.blockPosition().above());
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 4 == 0; // 0.2秒ごとに判定（移動阻害と幻聴を分かりやすく）
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide || !(entity.level() instanceof ServerLevel serverLevel)) {
            return true;
        }

        // 月の光を浴びていない（屋根の下・昼間・新月）場合は効果が進行しない
        if (!isInMoonlight(entity)) {
            return true;
        }

        // 頭上に狂気のパーティクル
        serverLevel.sendParticles(ParticleTypes.END_ROD,
                entity.getX(), entity.getEyeY() + 0.45D, entity.getZ(),
                1, 0.35D, 0.2D, 0.35D, 0.01D);

        if (entity instanceof Mob mob) {boolean isPassive = (mob instanceof AbstractVillager || mob instanceof Animal);
            boolean canAttack = mob.getAttribute(Attributes.ATTACK_DAMAGE) != null;

            if (isPassive || !canAttack) {
                // 村人・家畜・非戦闘モブ：恐慌（パニック）状態で猛スピードで逃げ回る
                if (mob instanceof PathfinderMob pathfinder) {
                    if (pathfinder.getNavigation().isDone() || mob.getRandom().nextFloat() < 0.45F) {
                        double rx = mob.getX() + (mob.getRandom().nextDouble() - 0.5D) * 18.0D;
                        double ry = mob.getY() + (mob.getRandom().nextDouble() - 0.5D) * 4.0D;
                        double rz = mob.getZ() + (mob.getRandom().nextDouble() - 0.5D) * 18.0D;
                        pathfinder.getNavigation().moveTo(rx, ry, rz, 1.55D); // パニック逃げ速度
                    }
                }
                // 怯えて頭をキョロキョロさせる演出
                mob.setYRot(mob.getYRot() + (mob.getRandom().nextFloat() - 0.5F) * 120.0F);
                mob.setYHeadRot(mob.getYRot());
                return true;
            }

            // 戦闘可能なモブ（敵・中立・味方問わず）：周囲のあらゆるモブと無差別に敵対
            if (mob.getTarget() == null || !mob.getTarget().isAlive() || mob.getRandom().nextFloat() < 0.35F) {
                List<LivingEntity> nearbyMobs = serverLevel.getEntitiesOfClass(
                        LivingEntity.class,
                        mob.getBoundingBox().inflate(14.0D),
                        other -> other != mob && other.isAlive()
                );
                if (!nearbyMobs.isEmpty()) {
                    LivingEntity target = nearbyMobs.get(mob.getRandom().nextInt(nearbyMobs.size()));
                    mob.setTarget(target);
                } else {
                    // 周囲に誰もいなければランダムに暴走
                    mob.setYRot(mob.getYRot() + (mob.getRandom().nextFloat() - 0.5F) * 90.0F);
                }
            }
        } else {
//            // プレイヤー：強い横揺さぶりで移動・回避を難しくする
//            Vec3 vel = entity.getDeltaMovement();
//            if (entity.getRandom().nextFloat() < 0.3F) {
//                // 不規則に大きくふらつかせる
//                double swayX = (entity.getRandom().nextDouble() - 0.5D) * 0.10D;
//                double swayZ = (entity.getRandom().nextDouble() - 0.5D) * 0.10D;
//                entity.setDeltaMovement(vel.x + swayX, Math.max(vel.y, 0.06D), vel.z + swayZ);
//                entity.hurtMarked = true;
//            }

            // 幻聴：背後や左右のランダムな位置から高頻度で不気味な音を鳴らす
            if (entity instanceof ServerPlayer player && entity.getRandom().nextFloat() < 0.30F) {
                SoundEvent sound = HALLUCINATION_SOUNDS[entity.getRandom().nextInt(HALLUCINATION_SOUNDS.length)];
                double offsetX = (entity.getRandom().nextDouble() - 0.5D) * 6.0D;
                double offsetZ = (entity.getRandom().nextDouble() - 0.5D) * 6.0D;
                float volume = 0.75F + entity.getRandom().nextFloat() * 0.45F;
                float pitch = 0.65F + entity.getRandom().nextFloat() * 0.65F;

                serverLevel.playSound(null,
                        player.getX() + offsetX, player.getY(), player.getZ() + offsetZ,
                        sound, SoundSource.HOSTILE, volume, pitch);
            }
        }

        return true;
    }
}