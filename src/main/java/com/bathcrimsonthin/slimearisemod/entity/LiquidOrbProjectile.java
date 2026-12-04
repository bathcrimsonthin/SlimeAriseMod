package com.bathcrimsonthin.slimearisemod.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class LiquidOrbProjectile extends Projectile implements ItemSupplier {

    private static final EntityDataAccessor<Boolean> DATA_IS_LAVA =
            SynchedEntityData.defineId(LiquidOrbProjectile.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_PUNCH_LAUNCHABLE =
            SynchedEntityData.defineId(LiquidOrbProjectile.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_LAUNCHED =
            SynchedEntityData.defineId(LiquidOrbProjectile.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private UUID targetUuid;
    private int hoverTicks = 18;

    public LiquidOrbProjectile(EntityType<? extends Projectile> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public LiquidOrbProjectile(Level level, @Nullable LivingEntity owner, @Nullable LivingEntity target,
                               double x, double y, double z, boolean isLava) {
        this(ModEntities.LIQUID_ORB, level);
        this.setOwner(owner);
        this.targetUuid = (target != null) ? target.getUUID() : null;
        this.setPos(x, y, z);
        this.xo = x;
        this.yo = y;
        this.zo = z;
        this.entityData.set(DATA_IS_LAVA, isLava);
    }

    public void setPunchLaunchable(boolean punchLaunchable) {
        this.entityData.set(DATA_PUNCH_LAUNCHABLE, punchLaunchable);
        if (punchLaunchable) {
            // プレイヤー手動生成時は水面・溶岩面から胸〜目線の高さ(約1.8ブロック上)まで高く浮かび上がる
            this.hoverTicks = 28;
        }
    }

    public boolean isPunchLaunchable() {
        return this.entityData.get(DATA_PUNCH_LAUNCHABLE);
    }

    public boolean isLaunched() {
        return this.entityData.get(DATA_LAUNCHED);
    }

    public boolean isLavaOrb() {
        return this.entityData.get(DATA_IS_LAVA);
    }

    @Override
    public @NotNull ItemStack getItem() {
        return new ItemStack(this.isLavaOrb() ? Items.MAGMA_CREAM : Items.HEART_OF_THE_SEA);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_IS_LAVA, false);
        builder.define(DATA_PUNCH_LAUNCHABLE, false);
        builder.define(DATA_LAUNCHED, false);
    }

    // --- 溶岩の中で生成されても燃える炎エフェクトを表示しない ---

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public boolean displayFireAnimation() {
        return false;
    }

    // --- 殴って（または右クリックで）確実に飛ばせるようにする当たり判定設定 ---

    @Override
    public boolean isPickable() {
        return this.isPunchLaunchable() && !this.isLaunched();
    }

    @Override
    public boolean isAttackable() {
        return this.isPunchLaunchable() && !this.isLaunched();
    }

    @Override
    public boolean canBeHitByProjectile() {
        return this.isPunchLaunchable() && !this.isLaunched();
    }

    @Override
    public float getPickRadius() {
        return (this.isPunchLaunchable() && !this.isLaunched()) ? 0.65F : 0.1F;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity attacker = source.getEntity();
        if (attacker != null && this.isPunchLaunchable() && !this.isLaunched()) {
            if (!this.level().isClientSide) {
                this.launchInLookDirection(attacker);
            }
            return true;
        }
        return false;
    }

    @Override
    public @NotNull InteractionResult interact(Player player, InteractionHand hand) {
        if (this.isPunchLaunchable() && !this.isLaunched()) {
            if (!this.level().isClientSide) {
                this.launchInLookDirection(player);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        return super.interact(player, hand);
    }

    private void launchInLookDirection(Entity shooter) {
        this.entityData.set(DATA_LAUNCHED, true);
        this.hoverTicks = 0;
        this.setOwner(shooter);

        Vec3 look = shooter.getLookAngle().normalize();
        this.shoot(look.x, look.y, look.z, 1.55F, 0.25F);
        this.hasImpulse = true;

        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                this.isLavaOrb() ? SoundEvents.FIRECHARGE_USE : SoundEvents.TRIDENT_THROW.value(),
                SoundSource.PLAYERS, 1.0F, 1.15F);
    }

    @Override
    public void tick() {
        // 前ティック座標を保持（クライアント補間のカクつき防止）
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();
        this.xRotO = this.getXRot();
        this.yRotO = this.getYRot();

        super.tick();

        if (this.level().isClientSide) {
            // クライアント側でも現在の速度ベクトルに沿って滑らかに座標を進める
            Vec3 clientVel = this.getDeltaMovement();
            this.setPos(this.getX() + clientVel.x, this.getY() + clientVel.y, this.getZ() + clientVel.z);

            if (this.tickCount % 2 == 0) {
                this.level().addParticle(
                        this.isLavaOrb() ? ParticleTypes.DRIPPING_LAVA : ParticleTypes.SPLASH,
                        this.getRandomX(0.25D),
                        this.getRandomY(),
                        this.getRandomZ(0.25D),
                        0.0D, 0.01D, 0.0D
                );
            }
            return;
        }

        // 1. 浮上フェーズ（液体からゆっくり浮かび上がる）
        if (this.hoverTicks > 0 && !this.isLaunched()) {
            this.hoverTicks--;
            double riseSpeed = 0.065D;
            this.setDeltaMovement(0.0D, riseSpeed, 0.0D);
            this.hasImpulse = true;
            this.setPos(this.getX(), this.getY() + riseSpeed, this.getZ());
            return;
        }

        // 2. プレイヤー手動生成モード（殴るまでその場で滑らかに浮遊待機）
        if (this.isPunchLaunchable() && !this.isLaunched()) {
            double bobY = Math.sin(this.tickCount * 0.14D) * 0.012D;
            this.setDeltaMovement(0.0D, bobY, 0.0D);
            this.hasImpulse = true;
            this.setPos(this.getX(), this.getY() + bobY, this.getZ());

            // 15秒（300ティック）経過で自然消滅
            if (this.tickCount > 300) {
                this.discard();
            }
            return;
        }

        // 3. 地球スライム使用時の自動発射フェーズ
        if (!this.isLaunched()) {
            this.entityData.set(DATA_LAUNCHED, true);
            Entity target = (this.targetUuid != null && this.level() instanceof ServerLevel sl)
                    ? sl.getEntity(this.targetUuid)
                    : null;

            if (target != null && target.isAlive()) {
                Vec3 dir = new Vec3(
                        target.getX() - this.getX(),
                        target.getY(0.5D) - this.getY(),
                        target.getZ() - this.getZ()
                ).normalize();
                this.shoot(dir.x, dir.y, dir.z, 1.15F, 1.0F);
                this.hasImpulse = true;
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                        this.isLavaOrb() ? SoundEvents.FIRECHARGE_USE : SoundEvents.TRIDENT_THROW.value(),
                        SoundSource.HOSTILE, 0.9F, 1.1F);
            } else {
                this.discard();
                return;
            }
        }

        // 4. 飛行中の衝突判定と滑らかな移動
        Vec3 motion = this.getDeltaMovement();
        HitResult hitResult = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hitResult.getType() != HitResult.Type.MISS) {
            this.onHit(hitResult);
            if (this.isRemoved()) {
                return;
            }
        }

        this.hasImpulse = true;
        this.setPos(this.getX() + motion.x, this.getY() + motion.y, this.getZ() + motion.z);

        if (this.tickCount > 160) {
            this.discard();
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (this.level().isClientSide) return;

        Entity hit = result.getEntity();
        Entity owner = this.getOwner();
        // 発射直後に自分自身に誤爆しないようにする
        if (hit == owner && this.tickCount < 5) {
            return;
        }

        float damage = this.isLavaOrb() ? 7.0F : 5.0F;
        hit.hurt(this.damageSources().mobProjectile(this, owner instanceof LivingEntity le ? le : null), damage);
        if (this.isLavaOrb()) {
            hit.igniteForSeconds(5);
        } else {
            hit.clearFire();
            Vec3 push = this.getDeltaMovement().normalize().scale(0.85D);
            hit.push(push.x, 0.35D, push.z);
        }

        this.spawnImpactEffects();
        this.discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!this.level().isClientSide) {
            this.spawnImpactEffects();
            this.discard();
        }
    }

    private void spawnImpactEffects() {
        if (this.level() instanceof ServerLevel serverLevel) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    this.isLavaOrb() ? SoundEvents.LAVA_EXTINGUISH : SoundEvents.GENERIC_SPLASH,
                    SoundSource.NEUTRAL, 0.9F, 1.0F);
            serverLevel.sendParticles(
                    this.isLavaOrb() ? ParticleTypes.LAVA : ParticleTypes.SPLASH,
                    this.getX(), this.getY(), this.getZ(),
                    16, 0.3D, 0.3D, 0.3D, 0.1D
            );
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("IsLava", this.isLavaOrb());
        tag.putBoolean("PunchLaunchable", this.isPunchLaunchable());
        tag.putBoolean("Launched", this.isLaunched());
        tag.putInt("HoverTicks", this.hoverTicks);
        if (this.targetUuid != null) {
            tag.putUUID("TargetUUID", this.targetUuid);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_IS_LAVA, tag.getBoolean("IsLava"));
        this.setPunchLaunchable(tag.getBoolean("PunchLaunchable"));
        this.entityData.set(DATA_LAUNCHED, tag.getBoolean("Launched"));
        this.hoverTicks = tag.getInt("HoverTicks");
        if (tag.hasUUID("TargetUUID")) {
            this.targetUuid = tag.getUUID("TargetUUID");
        }
    }
}