package com.bathcrimsonthin.slimearisemod.entity;

import com.bathcrimsonthin.slimearisemod.effect.LunacyEffect;
import com.bathcrimsonthin.slimearisemod.effect.ModEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public class MoonBeamEntity extends Entity {

    private static final EntityDataAccessor<Integer> DATA_AGE =
            SynchedEntityData.defineId(MoonBeamEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_DAMAGE =
            SynchedEntityData.defineId(MoonBeamEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_TELEGRAPH =
            SynchedEntityData.defineId(MoonBeamEntity.class, EntityDataSerializers.INT);

    public static final int TELEGRAPH_TICKS = 30;       // デフォルトの予告時間（1.5秒）
    public static final int STRIKE_DURATION_TICKS = 12; // 発射後の光の柱の表示時間（0.6秒）

    @Nullable
    private UUID ownerUuid;

    public MoonBeamEntity(EntityType<? extends MoonBeamEntity> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
    }

    public void setOwner(@Nullable LivingEntity owner) {
        this.ownerUuid = (owner != null) ? owner.getUUID() : null;
    }

    public void setBeamDamage(float damage) {
        this.entityData.set(DATA_DAMAGE, damage);
    }

    public float getBeamDamage() {
        return this.entityData.get(DATA_DAMAGE);
    }

    public void setTelegraphTicks(int ticks) {
        this.entityData.set(DATA_TELEGRAPH, Math.max(6, ticks));
    }

    public int getTelegraphTicks() {
        return this.entityData.get(DATA_TELEGRAPH);
    }

    public int getTotalTicks() {
        return this.getTelegraphTicks() + STRIKE_DURATION_TICKS;
    }

    public int getBeamAge() {
        return this.entityData.get(DATA_AGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_AGE, 0);
        builder.define(DATA_DAMAGE, 4.0F);
        builder.define(DATA_TELEGRAPH, TELEGRAPH_TICKS);
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            int age = this.getBeamAge() + 1;
            this.entityData.set(DATA_AGE, age);

            int telegraph = this.getTelegraphTicks();
            if (age < telegraph) {
                // 事前予告フェーズのみキラキラ（END_ROD）が地面に収束する
                if (age % 2 == 0) {
                    double r = 1.6D * (1.0D - (double) age / telegraph);
                    for (int i = 0; i < 6; i++) {
                        double ang = (Math.PI * 2.0D) * (i / 6.0D) + age * 0.25D;
                        serverLevel.sendParticles(ParticleTypes.END_ROD,
                                this.getX() + Math.cos(ang) * r,
                                this.getY() + 0.1D,
                                this.getZ() + Math.sin(ang) * r,
                                1, 0.0D, 0.0D, 0.0D, 0.0D);
                    }
                }
            } else if (age == telegraph) {
                // 着弾フェーズ：ビーコン光線のみ＋線分当たり判定
                this.triggerBeamStrike(serverLevel);
            }

            if (age >= this.getTotalTicks()) {
                this.discard();
            }
        }
    }

    private void triggerBeamStrike(ServerLevel level) {
        level.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.0F, 1.6F);

        LivingEntity owner = null;
        if (this.ownerUuid != null && level.getEntity(this.ownerUuid) instanceof LivingEntity living) {
            owner = living;
        }

        // MoonBeamRenderer と同じ計算で「空の月がある方向ベクトル」を求める
        float timeOfDay = level.getTimeOfDay(1.0F);
        float angleRad = timeOfDay * ((float) Math.PI * 2.0F);
        float dirX = Mth.sin(angleRad);
        float dirY = Math.max(-Mth.cos(angleRad), 0.25F);
        Vec3 moonDir = new Vec3(dirX, dirY, 0.0D).normalize();

        double beamLength = 48.0D; // 当たり判定を行う長さ
        double beamRadius = 1.2D;  // 光線の太さ判定（半径）

        Vec3 start = new Vec3(this.getX(), this.getY(), this.getZ());
        Vec3 end = start.add(moonDir.scale(beamLength));

        // まずはビーム全体を囲む大きなAABBで候補を絞り込む（負荷対策）
        AABB searchBox = new AABB(start, end).inflate(beamRadius + 1.0D);
        List<LivingEntity> candidates = level.getEntitiesOfClass(
                LivingEntity.class,
                searchBox,
                e -> e.isAlive() && !(e instanceof MoonSlimeEntity)
                        && (this.ownerUuid == null || !AlliedSlimeHelper.shouldProtectTarget(e, e))
        );

        float damage = this.getBeamDamage();
        for (LivingEntity victim : candidates) {
            // エンティティの中心（胴体付近）とビーム線分の最短距離が半径以内なら命中
            Vec3 targetCenter = victim.position().add(0.0D, victim.getBbHeight() * 0.5D, 0.0D);
            double distToBeam = distancePointToSegment(targetCenter, start, end);

            if (distToBeam <= beamRadius + (victim.getBbWidth() * 0.5D)) {
                if (owner != null) {
                    victim.hurt(level.damageSources().indirectMagic(this, owner), damage);
                } else {
                    victim.hurt(level.damageSources().magic(), damage);
                }
                victim.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, false, true));

                // 月の光を浴びている場合のみ狂気デバフを付与
                if (LunacyEffect.isInMoonlight(victim)) {
                    victim.addEffect(new MobEffectInstance(ModEffects.LUNACY, 140, 0, false, true));
                }
            }
        }
    }

    /**
     * 点 p から線分 ab までの最短距離を返す
     */
    private static double distancePointToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double lenSq = ab.lengthSqr();
        if (lenSq < 1.0E-6D) {
            return p.distanceTo(a);
        }
        double t = Mth.clamp(p.subtract(a).dot(ab) / lenSq, 0.0D, 1.0D);
        Vec3 closest = a.add(ab.scale(t));
        return p.distanceTo(closest);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        if (compound.hasUUID("Owner")) {
            this.ownerUuid = compound.getUUID("Owner");
        }
        this.entityData.set(DATA_AGE, compound.getInt("BeamAge"));
        this.entityData.set(DATA_DAMAGE, compound.getFloat("BeamDamage"));
        if (compound.contains("TelegraphTicks")) {
            this.entityData.set(DATA_TELEGRAPH, Math.max(6, compound.getInt("TelegraphTicks")));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        if (this.ownerUuid != null) {
            compound.putUUID("Owner", this.ownerUuid);
        }
        compound.putInt("BeamAge", this.getBeamAge());
        compound.putFloat("BeamDamage", this.getBeamDamage());
        compound.putInt("TelegraphTicks", this.getTelegraphTicks());
    }
}