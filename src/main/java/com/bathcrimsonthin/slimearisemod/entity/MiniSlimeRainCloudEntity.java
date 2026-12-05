package com.bathcrimsonthin.slimearisemod.entity;

import com.bathcrimsonthin.slimearisemod.particle.ModParticles;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * 雲スライムボールが命中したエンティティの頭上を滑らかに追尾し、
 * 小サイズの雲スライム（目・口なし）の姿でスライム雨を降らせるエンティティ
 */
public class MiniSlimeRainCloudEntity extends Entity {

    @Nullable
    private LivingEntity cachedTarget;
    @Nullable
    private UUID targetUuid;
    private int remainingTicks = 160;

    public MiniSlimeRainCloudEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public MiniSlimeRainCloudEntity(ServerLevel level, LivingEntity target, int durationTicks) {
        this(ModEntities.MINI_SLIME_RAIN_CLOUD, level);
        this.cachedTarget = target;
        this.targetUuid = target.getUUID();
        this.remainingTicks = durationTicks;
        double startY = target.getY() + target.getBbHeight() + 1.15D;
        this.setPos(target.getX(), startY, target.getZ());
        this.xo = target.getX();
        this.yo = startY;
        this.zo = target.getZ();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();
        this.yRotO = this.getYRot();

        super.tick();

        if (this.level().isClientSide) {
            // クライアント側でも現在の速度で滑らかに移動補間
            this.move(MoverType.SELF, this.getDeltaMovement());

            // 雲の底面（this.getY()）ぴったりから雨を発生させる
            for (int i = 0; i < 3; i++) {
                double rx = (this.random.nextDouble() - 0.5D) * 0.90D;
                double rz = (this.random.nextDouble() - 0.5D) * 0.90D;
                this.level().addParticle(ModParticles.SLIME_RAIN,
                        this.getX() + rx, this.getY() + 0.02D, this.getZ() + rz,
                        0.0D, 0.0D, 0.0D);
            }
            return;
        }

        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        if (--this.remainingTicks <= 0) {
            this.discard();
            return;
        }

        LivingEntity target = resolveTarget(serverLevel);
        if (target == null || !target.isAlive() || target.isRemoved()) {
            this.discard();
            return;
        }

        // 強制テレポートではなく、バネのような滑らかな速度追従（慣性＋減衰）
        double desiredX = target.getX();
        double desiredY = target.getY() + target.getBbHeight() + 1.15D + Math.sin(this.tickCount * 0.12D) * 0.12D;
        double desiredZ = target.getZ();

        double dx = desiredX - this.getX();
        double dy = desiredY - this.getY();
        double dz = desiredZ - this.getZ();

        // あまりに遠くへワープ（エンダーマンのテレポート等）した場合は近づける
        if (dx * dx + dy * dy + dz * dz > 64.0D) {
            this.setPos(desiredX, desiredY, desiredZ);
            this.setDeltaMovement(Vec3.ZERO);
        } else {
            Vec3 currentVel = this.getDeltaMovement();
            double vx = currentVel.x * 0.65D + dx * 0.22D;
            double vy = currentVel.y * 0.65D + dy * 0.24D;
            double vz = currentVel.z * 0.65D + dz * 0.22D;
            this.setDeltaMovement(vx, vy, vz);
            this.move(MoverType.SELF, this.getDeltaMovement());
        }

        // 向きも緩やかに追従
        float yawDiff = Mth.wrapDegrees(target.getYRot() - this.getYRot());
        this.setYRot(this.getYRot() + yawDiff * 0.15F);

        if (this.tickCount % 20 == 0) {
            serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.WEATHER_RAIN, SoundSource.NEUTRAL, 0.35F, 1.5F);
        }

        // 10 tickごとに移動速度低下、20 tickごとに水に弱いモブのみへ特攻ダメージ(4.0F)
        if (this.tickCount % 10 == 0) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 35, 1, false, true));

            if (this.tickCount % 20 == 0 && SlimeRainHelper.isSensitiveToSlimeRain(target)) {
                target.hurt(serverLevel.damageSources().drown(), 4.0F);
            }

            AABB miniBox = new AABB(
                    this.getX() - 0.85D, target.getY() - 0.5D, this.getZ() - 0.85D,
                    this.getX() + 0.85D, this.getY(), this.getZ() + 0.85D
            );
            SlimeRainHelper.applyRainEffectsToEntities(
                    serverLevel, miniBox, null, 0,
                    0.0F,
                    3.0F,
                    this.tickCount % 20 == 0
            );
        }
    }

    @Nullable
    private LivingEntity resolveTarget(ServerLevel level) {
        if (this.cachedTarget != null && this.cachedTarget.isAlive()) {
            return this.cachedTarget;
        }
        if (this.targetUuid != null) {
            Entity e = level.getEntity(this.targetUuid);
            if (e instanceof LivingEntity living) {
                this.cachedTarget = living;
                return living;
            }
        }
        return null;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        if (compound.hasUUID("TargetUUID")) {
            this.targetUuid = compound.getUUID("TargetUUID");
        }
        if (compound.contains("RemainingTicks")) {
            this.remainingTicks = compound.getInt("RemainingTicks");
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        if (this.targetUuid != null) {
            compound.putUUID("TargetUUID", this.targetUuid);
        }
        compound.putInt("RemainingTicks", this.remainingTicks);
    }
}