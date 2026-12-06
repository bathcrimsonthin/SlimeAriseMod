package com.bathcrimsonthin.slimearisemod.effect;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SpicyBreathEffect extends MobEffect {

    public SpicyBreathEffect(MobEffectCategory category, int color) {
        super(category, color);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        if (amplifier >= 1) {
            // 超激辛（カレーパン）：熱線判定のため毎ティック実行
            return true;
        }
        // 激辛（スライムボール）：12 tick (0.6秒) ごとに火球発射
        return duration % 12 == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide || !(entity.level() instanceof ServerLevel serverLevel)) {
            return true;
        }

        // 辛さで火を噴いている口元パーティクル
        Vec3 look = entity.getLookAngle().normalize();
        Vec3 mouthPos = entity.getEyePosition().add(look.scale(0.55D)).subtract(0.0D, 0.15D, 0.0D);

        if (amplifier >= 1) {
            // --- 超激辛（ブレイズカレーパン） ---
            if (entity.isShiftKeyDown()) {
                // スニーク中：貫通火炎熱線ビーム
                fireInfernoBeam(serverLevel, entity, mouthPos, look);
            } else {
                // 通常時：6 tick ごとに二重螺旋火球バラージ
                if (entity.tickCount % 6 == 0) {
                    fireSpiralFireballs(serverLevel, entity, mouthPos, look);
                }
            }
        } else {
            // --- 激辛（ブレイズスライムボール） ---
            fireSingleFireball(serverLevel, entity, mouthPos, look);
        }

        return true;
    }

    /**
     * 激辛：視線方向への単発火球
     */
    private void fireSingleFireball(ServerLevel level, LivingEntity shooter, Vec3 mouthPos, Vec3 look) {
        RandomSource random = level.getRandom();
        Vec3 dir = look.add(
                (random.nextDouble() - 0.5D) * 0.07D,
                (random.nextDouble() - 0.5D) * 0.07D,
                (random.nextDouble() - 0.5D) * 0.07D
        ).normalize();

        SmallFireball fireball = new SmallFireball(level, shooter, dir.scale(0.14D));
        fireball.setPos(mouthPos.x, mouthPos.y, mouthPos.z);
        level.addFreshEntity(fireball);

        level.playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(),
                SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.7F, 1.15F);
        level.sendParticles(ParticleTypes.FLAME, mouthPos.x, mouthPos.y, mouthPos.z,
                6, 0.08D, 0.08D, 0.08D, 0.06D);
    }

    /**
     * 超激辛（通常時）：視線軸を中心に二重螺旋を描いて飛ぶ火球バラージ
     */
    private void fireSpiralFireballs(ServerLevel level, LivingEntity shooter, Vec3 mouthPos, Vec3 look) {
        Vec3 upRef = Math.abs(look.y) > 0.95D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 right = look.cross(upRef).normalize();
        Vec3 up = right.cross(look).normalize();

        double baseAngle = (shooter.tickCount * 0.45D) % (Math.PI * 2.0D);

        for (int i = 0; i < 2; i++) {
            double angle = baseAngle + i * Math.PI;
            Vec3 radialOffset = right.scale(Math.cos(angle) * 0.22D).add(up.scale(Math.sin(angle) * 0.22D));
            Vec3 spawnPos = mouthPos.add(radialOffset);
            Vec3 spiralDir = look.add(radialOffset.scale(0.45D)).normalize();

            SmallFireball fireball = new SmallFireball(level, shooter, spiralDir.scale(0.18D));
            fireball.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
            level.addFreshEntity(fireball);
        }

        level.playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(),
                SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.9F, 0.95F + level.random.nextFloat() * 0.25F);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, mouthPos.x, mouthPos.y, mouthPos.z,
                8, 0.12D, 0.12D, 0.12D, 0.08D);
    }

    /**
     * 超激辛（スニーク時）：貫通型の極太火炎熱線ビーム
     */
    private void fireInfernoBeam(ServerLevel level, LivingEntity shooter, Vec3 mouthPos, Vec3 look) {
        double maxRange = 14.0D;
        double step = 0.6D;
        Set<LivingEntity> hitEntities = new HashSet<>();

        Vec3 upRef = Math.abs(look.y) > 0.95D ? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 right = look.cross(upRef).normalize();
        Vec3 up = right.cross(look).normalize();

        for (double dist = 0.8D; dist <= maxRange; dist += step) {
            Vec3 point = mouthPos.add(look.scale(dist));

            // 壁に当たったらそこで熱線を止める
            if (!level.getBlockState(net.minecraft.core.BlockPos.containing(point)).getCollisionShape(level, net.minecraft.core.BlockPos.containing(point)).isEmpty()) {
                level.sendParticles(ParticleTypes.LAVA, point.x, point.y, point.z, 2, 0.15D, 0.15D, 0.15D, 0.05D);
                break;
            }

            // 螺旋を纏った極太ビームのパーティクル表現
            double swirl = dist * 1.4D - shooter.tickCount * 0.6D;
            Vec3 ringOffset = right.scale(Math.cos(swirl) * 0.28D).add(up.scale(Math.sin(swirl) * 0.28D));

            level.sendParticles(ParticleTypes.FLAME, point.x, point.y, point.z,
                    2, 0.08D, 0.08D, 0.08D, 0.02D);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    point.x + ringOffset.x, point.y + ringOffset.y, point.z + ringOffset.z,
                    1, 0.02D, 0.02D, 0.02D, 0.01D);

            // ビーム上の敵モブを貫通して捕捉
            AABB hitbox = new AABB(point, point).inflate(0.65D);
            List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, hitbox,
                    e -> e != shooter && e.isAlive());
            hitEntities.addAll(targets);
        }

        // 4 tick (0.2秒) ごとに連続ヒット＆強ノックバック＆炎上
        if (shooter.tickCount % 4 == 0) {
            for (LivingEntity target : hitEntities) {
                target.igniteForSeconds(6.0F);
                target.hurt(shooter.damageSources().inFire(), 4.5F);
                target.push(look.x * 0.35D, 0.12D, look.z * 0.35D);
                target.hurtMarked = true;
            }
            level.playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(),
                    SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.85F, 0.75F);
        }
    }
}