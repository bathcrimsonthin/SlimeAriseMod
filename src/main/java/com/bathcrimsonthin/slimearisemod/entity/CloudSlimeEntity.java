package com.bathcrimsonthin.slimearisemod.entity;

import com.bathcrimsonthin.slimearisemod.particle.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

public class CloudSlimeEntity extends Slime {

    // 行動フェーズ: 0 = 浮遊(非戦闘), 1 = 降雨ホバリング(戦闘中), 2 = 雲散・地上補充(逃走)
    public static final int STATE_FLOATING = 0;
    public static final int STATE_RAINING = 1;
    public static final int STATE_RECHARGING = 2;

    private static final EntityDataAccessor<Integer> DATA_CLOUD_STATE =
            SynchedEntityData.defineId(CloudSlimeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_CLOUD_CHARGE =
            SynchedEntityData.defineId(CloudSlimeEntity.class, EntityDataSerializers.FLOAT);

    private static final int MAX_RAIN_TICKS = 240;      // 12.0秒間 降雨できる
    private static final int SHRINK_TICKS = 8;          // 0.4秒で一気に縮む
    private static final int GROUND_WAIT_TICKS = 60;    // 基本待機時間 3.0秒（環境に応じて短縮）
    private static final int EXPAND_TICKS = 8;          // 0.4秒で一気に膨らむ

    private int stateTimer = MAX_RAIN_TICKS;
    private int groundWaitTimer = 0;
    private float wanderYaw = 0.0F;
    private int wanderChangeTimer = 0;

    public CloudSlimeEntity(EntityType<? extends Slime> entityType, Level level) {
        super(entityType, level);
        this.wanderYaw = this.random.nextFloat() * 360.0F;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.24D)
                .add(Attributes.FOLLOW_RANGE, 24.0D)
                .add(Attributes.ATTACK_DAMAGE, 0.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_CLOUD_STATE, STATE_FLOATING);
        builder.define(DATA_CLOUD_CHARGE, 1.0F);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new GroundRechargeFleeGoal(this));

        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(
                this, Player.class, 10, true, false,
                target -> !AlliedSlimeHelper.shouldProtectTarget(this, target)
        ));
    }

    @Override
    public void setSize(int size, boolean resetHealth) {
        super.setSize(size, resetHealth);
        // 体力を半減（中サイズ: 2, 大サイズ: 8）
        double maxHealth = Math.max(1.0D, (double) (size * size) * 0.5D);
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealth);
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0.0D);
        if (resetHealth) {
            this.setHealth((float) maxHealth);
        }
        this.refreshDimensions();
    }

    @Override
    public @NotNull EntityDimensions getDefaultDimensions(@NotNull Pose pose) {
        int size = this.getSize();
        float width = 0.52F * 2.2F * size;
        float height = 0.52F * 0.62F * size;
        return EntityDimensions.scalable(width, height);
    }

    @Override
    public void jumpFromGround() {
        Vec3 vec3 = this.getDeltaMovement();
        this.setDeltaMovement(vec3.x, (double) this.getJumpPower() * 0.58D, vec3.z);
        this.hasImpulse = true;
    }

    public int getCloudState() {
        return this.entityData.get(DATA_CLOUD_STATE);
    }

    public void setCloudState(int state) {
        this.entityData.set(DATA_CLOUD_STATE, state);
    }

    /** 0.0F(完全に雲が消滅) ～ 1.0F(満タン) */
    public float getCloudCharge() {
        return this.entityData.get(DATA_CLOUD_CHARGE);
    }

    public void setCloudCharge(float charge) {
        this.entityData.set(DATA_CLOUD_CHARGE, Mth.clamp(charge, 0.0F, 1.0F));
    }

    public boolean hasInnerCloud() {
        return this.getCloudCharge() > 0.01F;
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            this.tickCloudBehavior(serverLevel);
        } else if (this.level().isClientSide) {
            this.tickClientParticles();
        }
    }

    private void tickCloudBehavior(ServerLevel level) {
        LivingEntity target = this.getTarget();
        if (target != null && (!target.isAlive() || AlliedSlimeHelper.shouldProtectTarget(this, target))) {
            this.setTarget(null);
            target = null;
        }

        int state = this.getCloudState();

        // 1. 降らしきった後のサイクル：一気に縮む -> 落ちる -> プレイヤーから逃げながら待つ -> 一気に膨らむ
        if (state == STATE_RECHARGING) {
            this.setNoGravity(false);
            this.stateTimer++;

            if (this.stateTimer <= SHRINK_TICKS) {
                float shrinkCharge = 1.0F - ((float) this.stateTimer / (float) SHRINK_TICKS);
                this.setCloudCharge(shrinkCharge);
            } else if (this.groundWaitTimer < GROUND_WAIT_TICKS) {
                this.setCloudCharge(0.0F);
                Vec3 vel = this.getDeltaMovement();
                if (!this.onGround() && vel.y < -0.16D) {
                    this.setDeltaMovement(vel.x, -0.16D, vel.z);
                }

                // 着地後、または水中にいる間は環境に応じた回復速度でカウントを進める
                if (this.onGround() || this.isInWater()) {
                    int recoverySpeed = this.getEnvironmentRecoveryRate(level);
                    this.groundWaitTimer += recoverySpeed;

                    // 水中や雨天で急速回復しているときは水しぶきパーティクルを発生
                    if (recoverySpeed > 1 && this.tickCount % 4 == 0) {
                        level.sendParticles(ParticleTypes.SPLASH,
                                this.getX(), this.getY() + 0.2D, this.getZ(),
                                3, this.getBbWidth() * 0.35D, 0.1D, this.getBbWidth() * 0.35D, 0.05D);
                    }
                }
            } else {
                int expandElapsed = this.groundWaitTimer - GROUND_WAIT_TICKS + 1;
                this.groundWaitTimer++;
                float expandCharge = (float) expandElapsed / (float) EXPAND_TICKS;
                this.setCloudCharge(expandCharge);

                if (expandElapsed >= EXPAND_TICKS) {
                    this.setCloudCharge(1.0F);
                    this.stateTimer = MAX_RAIN_TICKS;
                    this.groundWaitTimer = 0;
                    this.setCloudState(target != null ? STATE_RAINING : STATE_FLOATING);
                    level.playSound(null, this.getX(), this.getY(), this.getZ(),
                            SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 0.9F, 1.35F);
                }
            }
            return;
        }

        // 最小サイズ(size=1)は雨を降らせず、低空をふわふわ漂うのみ
        if (this.isTiny()) {
            this.setCloudState(STATE_FLOATING);
            this.setCloudCharge(1.0F);
            this.tickFloatingMovement(level, null, 2.5D);
            return;
        }

        // 2. 戦闘中：降雨ホバリングフェーズ
        if (target != null) {
            if (state != STATE_RAINING) {
                this.setCloudState(STATE_RAINING);
            }
            this.setCloudCharge(1.0F);

            // 通常ジャンプでは当てにくいが届く高度（跳躍力上昇Iがあれば余裕で届く塩梅）
            double desiredHeight = 4.15D + (this.getSize() * 0.15D);
            this.tickFloatingMovement(level, target, desiredHeight);

            this.performSlimeRain(level);

            this.stateTimer--;

            if (this.stateTimer <= 0) {
                this.stateTimer = 0;
                this.groundWaitTimer = 0;
                this.setCloudState(STATE_RECHARGING);
                this.setNoGravity(false);
                level.playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.WEATHER_RAIN, SoundSource.HOSTILE, 0.7F, 1.5F);
            }
        } else {
            // 3. 非戦闘時：雲擬態・ふわふわ浮遊フェーズ
            if (state != STATE_FLOATING) {
                this.setCloudState(STATE_FLOATING);
            }
            this.setCloudCharge(1.0F);
            if (this.stateTimer < MAX_RAIN_TICKS) {
                this.stateTimer = Math.min(MAX_RAIN_TICKS, this.stateTimer + 2);
            }
            this.tickFloatingMovement(level, null, 7.5D + (this.getSize() * 1.2D));
        }
    }

    /**
     * 環境（水中、雨天、高湿度バイオーム、湿ったブロック上）に応じた回復速度倍率を返す
     */
    private int getEnvironmentRecoveryRate(ServerLevel level) {
        BlockPos pos = this.blockPosition();

        if (this.isInWater()) {
            return 3;
        }

        if (level.isRainingAt(pos)) {
            return 2;
        }

        BlockState below = level.getBlockState(pos.below());
        boolean onWetBlock = below.is(Blocks.MUD) || below.is(Blocks.MUDDY_MANGROVE_ROOTS)
                || below.is(Blocks.CLAY) || below.is(Blocks.WET_SPONGE) || below.is(Blocks.MOSS_BLOCK);

        var biome = level.getBiome(pos).value();
        boolean isHumidBiome = biome.hasPrecipitation() && biome.getBaseTemperature() >= 0.8F;

        if (onWetBlock || isHumidBiome) {
            return (this.tickCount % 2 == 0) ? 2 : 1;
        }

        return 1;
    }

    /**
     * 空中での浮遊移動
     */
    private void tickFloatingMovement(ServerLevel level, @Nullable LivingEntity target, double desiredHeightAboveGroundOrTarget) {
        this.setNoGravity(true);

        double targetX;
        double targetY;
        double targetZ;
        double speed;

        if (target != null) {
            targetX = target.getX();
            targetZ = target.getZ();
            targetY = target.getY() + desiredHeightAboveGroundOrTarget;
            // 追尾速度を現行(0.036D)の0.8倍に調整し、横移動で雨の範囲から抜け出しやすくする
            speed = 0.0288D;
            this.lookAt(target, 12.0F, 12.0F);
        } else {
            if (--this.wanderChangeTimer <= 0) {
                this.wanderChangeTimer = 70 + this.random.nextInt(90);
                this.wanderYaw += (this.random.nextFloat() - 0.5F) * 120.0F;
            }
            float rad = this.wanderYaw * Mth.DEG_TO_RAD;
            targetX = this.getX() - Mth.sin(rad) * 4.0D;
            targetZ = this.getZ() + Mth.cos(rad) * 4.0D;

            BlockPos groundPos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, this.blockPosition());
            double bobbing = Math.sin(this.tickCount * 0.055D) * 0.75D;
            targetY = groundPos.getY() + desiredHeightAboveGroundOrTarget + bobbing;
            speed = 0.018D;
            this.setYRot(this.wanderYaw);
            this.yBodyRot = this.wanderYaw;
        }

        double dx = targetX - this.getX();
        double dy = targetY - this.getY();
        double dz = targetZ - this.getZ();
        double horizDist = Math.sqrt(dx * dx + dz * dz);

        Vec3 vel = this.getDeltaMovement();
        double vx = vel.x * 0.86D;
        double vy = vel.y * 0.82D;
        double vz = vel.z * 0.86D;

        if (horizDist > 0.35D) {
            vx += (dx / horizDist) * speed;
            vz += (dz / horizDist) * speed;
        }

        vy += Mth.clamp(dy * 0.030D, -0.07D, 0.08D);

        this.setDeltaMovement(vx, vy, vz);
    }

    private void performSlimeRain(ServerLevel level) {
        double radius = this.getBbWidth() * 0.55D;
        double rainBottomY = this.getY() - 6.5D;

        int dropCount = 2 + this.getSize();
        for (int i = 0; i < dropCount; i++) {
            double rx = this.getX() + (this.random.nextDouble() * 2.0D - 1.0D) * radius;
            double rz = this.getZ() + (this.random.nextDouble() * 2.0D - 1.0D) * radius;
            double ry = this.getY() + 0.05D;
            level.sendParticles(ModParticles.SLIME_RAIN, rx, ry, rz, 1, 0.0D, 0.0D, 0.0D, 0.0D);

            // 途中でブロックや水面に遮られていない場合のみ下方の雨粒を表示
            double lowerY = ry - 3.6D;
            if (!SlimeRainHelper.isBlockedByCover(level, rx, this.getY(), rz, lowerY)) {
                level.sendParticles(ModParticles.SLIME_RAIN, rx, lowerY, rz, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }

        if (this.tickCount % 25 == 0) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.WEATHER_RAIN, SoundSource.HOSTILE, 0.45F, 1.25F);
        }

        // 10 tickごとに鈍足、20 tickごとに通常ダメージ(1.0F/1.5F) + 水に弱いモブ特攻(+4.0F)
        if (this.tickCount % 10 == 0) {
            AABB rainBox = new AABB(
                    this.getX() - radius, rainBottomY, this.getZ() - radius,
                    this.getX() + radius, this.getY(), this.getZ() + radius
            );
            int slownessAmp = (this.getSize() >= 4) ? 1 : 0;
            float baseDamage = (this.getSize() >= 4) ? 1.5F : 1.0F;
            boolean applyDamage = (this.tickCount % 20 == 0);

            SlimeRainHelper.applyRainEffectsToEntities(
                    level, rainBox, this, slownessAmp, baseDamage, 4.0F, applyDamage
            );
        }
    }

    private void tickClientParticles() {
        if (this.getCloudState() != STATE_RECHARGING && this.random.nextInt(4) == 0) {
            double r = this.getBbWidth() * 0.45D;
            this.level().addParticle(
                    ParticleTypes.CLOUD,
                    this.getX() + (this.random.nextDouble() * 2.0D - 1.0D) * r,
                    this.getY() + 0.1D,
                    this.getZ() + (this.random.nextDouble() * 2.0D - 1.0D) * r,
                    0.0D, -0.01D, 0.0D
            );
        }
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putInt("CloudState", this.getCloudState());
        compound.putInt("CloudStateTimer", this.stateTimer);
        compound.putInt("CloudGroundWaitTimer", this.groundWaitTimer);
        compound.putFloat("CloudCharge", this.getCloudCharge());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        if (compound.contains("CloudState")) {
            this.setCloudState(compound.getInt("CloudState"));
        }
        if (compound.contains("CloudStateTimer")) {
            this.stateTimer = compound.getInt("CloudStateTimer");
        }
        if (compound.contains("CloudGroundWaitTimer")) {
            this.groundWaitTimer = compound.getInt("CloudGroundWaitTimer");
        }
        if (compound.contains("CloudCharge")) {
            this.setCloudCharge(compound.getFloat("CloudCharge"));
        }
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType spawnType, @Nullable SpawnGroupData spawnGroupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
        this.setCloudState(STATE_FLOATING);
        this.setCloudCharge(1.0F);
        this.stateTimer = MAX_RAIN_TICKS;
        this.groundWaitTimer = 0;
        return data;
    }

    @Override
    protected boolean isDealsDamage() {
        return false;
    }

    @Override
    protected @NotNull ParticleOptions getParticleType() {
        return new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.SLIME_BALL));
    }

    /**
     * 雲がない時（STATE_RECHARGING）はプレイヤーから反対方向へ跳ねて逃げるAIゴール
     */
    private static class GroundRechargeFleeGoal extends Goal {
        private final CloudSlimeEntity slime;
        private float chosenDegrees;
        private int nextRandomizeTime;

        public GroundRechargeFleeGoal(CloudSlimeEntity slime) {
            this.slime = slime;
            this.setFlags(EnumSet.of(Goal.Flag.JUMP, Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.slime.getCloudState() == STATE_RECHARGING && !this.slime.isPassenger();
        }

        @Override
        public void tick() {
            LivingEntity threat = this.slime.getTarget();
            if (threat == null || !threat.isAlive()) {
                threat = this.slime.level().getNearestPlayer(this.slime, 16.0D);
            }

            if (threat != null) {
                double awayX = this.slime.getX() - threat.getX();
                double awayZ = this.slime.getZ() - threat.getZ();
                this.chosenDegrees = (float) (Mth.atan2(awayZ, awayX) * Mth.RAD_TO_DEG) - 90.0F;
            } else if (--this.nextRandomizeTime <= 0) {
                this.nextRandomizeTime = 30 + this.slime.getRandom().nextInt(40);
                this.chosenDegrees = (float) this.slime.getRandom().nextInt(360);
            }

            if (this.slime.getMoveControl() instanceof Slime.SlimeMoveControl moveControl) {
                moveControl.setDirection(this.chosenDegrees, false);
                moveControl.setWantedMovement(1.0D);
            }
        }
    }
}