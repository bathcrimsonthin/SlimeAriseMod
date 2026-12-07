package com.bathcrimsonthin.slimearisemod.entity;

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
import net.minecraft.util.TimeUtil;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.ResetUniversalAngerTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

public class EndCrystalSlimeEntity extends Slime implements NeutralMob {

    private static final EntityDataAccessor<Integer> DATA_REMAINING_ANGER_TIME =
            SynchedEntityData.defineId(EndCrystalSlimeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_HEAL_TARGET_ID =
            SynchedEntityData.defineId(EndCrystalSlimeEntity.class, EntityDataSerializers.INT);

    private static final UniformInt PERSISTENT_ANGER_TIME = TimeUtil.rangeOfSeconds(20, 39);

    @Nullable
    private UUID persistentAngerTarget;
    private boolean detonated = false;

    public EndCrystalSlimeEntity(EntityType<? extends Slime> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.32D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_REMAINING_ANGER_TIME, 0);
        builder.define(DATA_HEAL_TARGET_ID, -1);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new SlimeAttackGoal(this));
        this.goalSelector.addGoal(3, new SlimeRandomDirectionGoal(this));
        this.goalSelector.addGoal(5, new SlimeKeepOnJumpingGoal(this));

        this.targetSelector.addGoal(1, new SlimeHurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                target -> !AlliedSlimeHelper.isAlliedSlime(this) && this.isAngryAt(target)));
        this.targetSelector.addGoal(3, new ResetUniversalAngerTargetGoal<>(this, false));
    }

    @Override
    public void setSize(int size, boolean resetHealth) {
        super.setSize(size, resetHealth);
        double maxHealth = (double) (size * size);
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealth);
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue((double) (size));
        if (resetHealth) {
            this.setHealth((float) maxHealth);
        }
    }

    public int getHealTargetEntityId() {
        return this.entityData.get(DATA_HEAL_TARGET_ID);
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            // 味方召喚個体は敵対・自爆を一切行わず、無差別回復ビームのみに専念する
            if (AlliedSlimeHelper.isAlliedSlime(this)) {
                if (this.getTarget() != null) {
                    this.setTarget(null);
                }
                if (this.isAngry()) {
                    this.stopBeingAngry();
                }
                this.tickHealingBeam(serverLevel);
                return;
            }

            this.updatePersistentAnger(serverLevel, true);

            // 攻撃対象がクリエイティブ・スペクテイター等で攻撃不可になった場合はターゲット解除
            LivingEntity attackTarget = this.getTarget();
            if (attackTarget != null && (!attackTarget.isAlive()
                    || !this.canAttack(attackTarget)
                    || AlliedSlimeHelper.shouldProtectTarget(this, attackTarget))) {
                this.setTarget(null);
                attackTarget = null;
            }

            // 1. 敵対状態の場合：攻撃可能なターゲットに接近したらノータイムでエンドクリスタル爆発
            if (attackTarget != null) {
                this.entityData.set(DATA_HEAL_TARGET_ID, -1);
                double triggerDist = 1.65D + (this.getSize() * 0.35D);
                if (this.distanceToSqr(attackTarget) <= triggerDist * triggerDist) {
                    this.detonateLikeEndCrystal(serverLevel);
                    return;
                }
            } else {
                // 2. 中立・非戦闘時：サイズ2以上なら周囲の傷ついたモブ・プレイヤーを回復
                this.tickHealingBeam(serverLevel);
            }
        } else if (this.level().isClientSide) {
            if (this.random.nextInt(3) == 0) {
                this.level().addParticle(
                        ParticleTypes.PORTAL,
                        this.getRandomX(0.5D),
                        this.getRandomY(),
                        this.getRandomZ(0.5D),
                        (this.random.nextDouble() - 0.5D) * 0.4D,
                        (this.random.nextDouble() - 0.5D) * 0.4D,
                        (this.random.nextDouble() - 0.5D) * 0.4D
                );
            }
            if (!this.isTiny() && this.random.nextInt(4) == 0) {
                this.level().addParticle(
                        ParticleTypes.END_ROD,
                        this.getRandomX(0.4D),
                        this.getY(0.5D),
                        this.getRandomZ(0.4D),
                        0.0D, 0.02D, 0.0D
                );
            }
        }
    }

    private static final float ENDER_DRAGON_BASE_HEALTH = 200.0F;

    /**
     * 周囲の傷ついたモブ・プレイヤーを距離順に回復（最小サイズは回復能力なし）
     */
    private void tickHealingBeam(ServerLevel level) {
        if (this.isTiny()) {
            this.entityData.set(DATA_HEAL_TARGET_ID, -1);
            return;
        }

        LivingEntity healTarget = this.findHealTarget(level);
        if (healTarget == null) {
            this.entityData.set(DATA_HEAL_TARGET_ID, -1);
            return;
        }

        this.entityData.set(DATA_HEAL_TARGET_ID, healTarget.getId());

        // 10 tick (0.5秒) ごとに回復実行（バニラのエンドクリスタルと同じ周期）
        if (this.tickCount % 10 == 0) {
            float amplifier = 4.0f;
            float dragonHealEquivalent = 0.5F * this.getSize() * amplifier;
            float healAmount = (dragonHealEquivalent * 20.0F / ENDER_DRAGON_BASE_HEALTH)
                    * (healTarget.getMaxHealth() / 20.0F);
            healTarget.heal(Math.max(0.05F, healAmount));

            if (healTarget instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                com.bathcrimsonthin.slimearisemod.advancement.ModCriteria.HEALED_BY_END_CRYSTAL_SLIME.trigger(serverPlayer);
            }
        }
    }

    @Nullable
    private LivingEntity findHealTarget(ServerLevel level) {
        double healRange = 2.0D + (this.getSize() * 0.75D);
        AABB searchBox = this.getBoundingBox().inflate(healRange);
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, searchBox,
                e -> e != this
                        && e.isAlive()
                        && e.getHealth() < e.getMaxHealth()
                        && !(e instanceof EndCrystalSlimeEntity));

        return candidates.stream()
                .min(Comparator.comparingDouble(this::distanceToSqr))
                .orElse(null);
    }

    /**
     * 敵対して接近した瞬間のノータイム・エンドクリスタル爆発
     * 鉄格子（檻）に覆われているため通常のエンドクリスタル(6.0F)より威力が減衰している
     */
    private void detonateLikeEndCrystal(ServerLevel level) {
        if (this.detonated || AlliedSlimeHelper.isAlliedSlime(this)) {
            return;
        }
        this.detonated = true;

        int size = this.getSize();
        float power;
        if (size >= 4) {
            power = 3.8F;
        } else if (size >= 2) {
            power = 3.0F;
        } else {
            power = 2.2F;
        }

        Level.ExplosionInteraction interaction = com.bathcrimsonthin.slimearisemod.config.SlimeAriseConfig.get().behavior.allowEndCrystalSlimeBlockGriefing
                ? Level.ExplosionInteraction.BLOCK
                : Level.ExplosionInteraction.NONE;

        level.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.6F, 1.05F);
        level.explode(this, this.getX(), this.getY(0.5D), this.getZ(), power, interaction);

        this.discard();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (this.detonated) {
            this.setRemoved(reason);
            return;
        }
        super.remove(reason);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        int linkedId = this.getHealTargetEntityId();
        Entity linkedEntity = (linkedId != -1) ? this.level().getEntity(linkedId) : null;

        boolean result = super.hurt(source, amount);
        if (result && !this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            Entity attacker = source.getEntity();

            // 回復ビームで繋がっていたモブにも逆流ダメージを与える
            if (linkedEntity instanceof LivingEntity healedMob && healedMob.isAlive() && healedMob != attacker) {
                float feedbackDamage = Math.max(amount, 4.0F + this.getSize() * 1.5F);
                DamageSource linkDamage = (attacker != null)
                        ? this.damageSources().explosion(this, attacker)
                        : this.damageSources().magic();
                healedMob.hurt(linkDamage, feedbackDamage);

                serverLevel.playSound(null, healedMob.getX(), healedMob.getY(), healedMob.getZ(),
                        SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.2F, 0.85F);
                serverLevel.sendParticles(ParticleTypes.CRIT,
                        healedMob.getX(), healedMob.getY(0.5D), healedMob.getZ(),
                        12, 0.35D, 0.35D, 0.35D, 0.15D);
            }

            // 味方個体は被弾しても敵対・爆発しない
            if (AlliedSlimeHelper.isAlliedSlime(this)) {
                return true;
            }

            // クリエイティブ・スペクテイター等の攻撃不可対象（canAttack == false）には敵対・爆発しない
            if (attacker instanceof LivingEntity living
                    && this.canAttack(living)
                    && !AlliedSlimeHelper.shouldProtectTarget(this, living)) {
                this.setTarget(living);
                this.startPersistentAngerTimer();
            }
        }
        return result;
    }

    // --- NeutralMob 実装 ---

    @Override
    public int getRemainingPersistentAngerTime() {
        return this.entityData.get(DATA_REMAINING_ANGER_TIME);
    }

    @Override
    public void setRemainingPersistentAngerTime(int remainingPersistentAngerTime) {
        this.entityData.set(DATA_REMAINING_ANGER_TIME, remainingPersistentAngerTime);
    }

    @Nullable
    @Override
    public UUID getPersistentAngerTarget() {
        return this.persistentAngerTarget;
    }

    @Override
    public void setPersistentAngerTarget(@Nullable UUID persistentAngerTarget) {
        this.persistentAngerTarget = persistentAngerTarget;
    }

    @Override
    public void startPersistentAngerTimer() {
        if (AlliedSlimeHelper.isAlliedSlime(this)) {
            return;
        }
        this.setRemainingPersistentAngerTime(PERSISTENT_ANGER_TIME.sample(this.random));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        this.addPersistentAngerSaveData(compound);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.readPersistentAngerSaveData(this.level(), compound);
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType spawnType, @Nullable SpawnGroupData spawnGroupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
        if (this.random.nextFloat() < 0.75F) {
            int size = (this.random.nextFloat() < 0.35F) ? 4 : 2;
            this.setSize(size, true);
        }
        return data;
    }

    @Override
    protected boolean isDealsDamage() {
        return false;
    }

    @Override
    protected @NotNull ParticleOptions getParticleType() {
        if (this.isTiny()) {
            return new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.END_CRYSTAL));
        }
        return new net.minecraft.core.particles.BlockParticleOption(
                ParticleTypes.BLOCK,
                net.minecraft.world.level.block.Blocks.IRON_BARS.defaultBlockState()
        );
    }

    // --- 親クラス Slime の内部AIゴール互換 ---

    private static class SlimeAttackGoal extends Goal {
        private final EndCrystalSlimeEntity slime;
        private int growTiredTimer;

        public SlimeAttackGoal(EndCrystalSlimeEntity slime) {
            this.slime = slime;
            this.setFlags(EnumSet.of(Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (AlliedSlimeHelper.isAlliedSlime(this.slime)) {
                return false;
            }
            LivingEntity target = this.slime.getTarget();
            return target != null && target.isAlive() && this.slime.canAttack(target);
        }

        @Override
        public void start() {
            this.growTiredTimer = 300;
            super.start();
        }

        @Override
        public boolean canContinueToUse() {
            if (AlliedSlimeHelper.isAlliedSlime(this.slime)) {
                return false;
            }
            LivingEntity target = this.slime.getTarget();
            if (target == null || !target.isAlive() || !this.slime.canAttack(target)) {
                return false;
            }
            return --this.growTiredTimer > 0;
        }

        @Override
        public void tick() {
            LivingEntity target = this.slime.getTarget();
            if (target != null) {
                this.slime.lookAt(target, 10.0F, 10.0F);
                ((Slime.SlimeMoveControl) this.slime.getMoveControl()).setDirection(this.slime.getYRot(), true);
            }
        }
    }

    private static class SlimeRandomDirectionGoal extends Goal {
        private final EndCrystalSlimeEntity slime;
        private float chosenDegrees;
        private int nextRandomizeTime;

        public SlimeRandomDirectionGoal(EndCrystalSlimeEntity slime) {
            this.slime = slime;
            this.setFlags(EnumSet.of(Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.slime.getTarget() == null
                    && (this.slime.onGround() || this.slime.isInWater() || this.slime.isInLava());
        }

        @Override
        public void tick() {
            if (--this.nextRandomizeTime <= 0) {
                this.nextRandomizeTime = 40 + this.slime.getRandom().nextInt(60);
                this.chosenDegrees = (float) this.slime.getRandom().nextInt(360);
            }
            ((Slime.SlimeMoveControl) this.slime.getMoveControl()).setDirection(this.chosenDegrees, false);
        }
    }

    private static class SlimeKeepOnJumpingGoal extends Goal {
        private final EndCrystalSlimeEntity slime;

        public SlimeKeepOnJumpingGoal(EndCrystalSlimeEntity slime) {
            this.slime = slime;
            this.setFlags(EnumSet.of(Goal.Flag.JUMP, Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return !this.slime.isPassenger();
        }

        @Override
        public void tick() {
            ((Slime.SlimeMoveControl) this.slime.getMoveControl()).setWantedMovement(1.0D);
        }
    }

    private static class SlimeHurtByTargetGoal extends net.minecraft.world.entity.ai.goal.target.TargetGoal {
        private final EndCrystalSlimeEntity slime;
        private int timestamp;

        public SlimeHurtByTargetGoal(EndCrystalSlimeEntity slime) {
            super(slime, true);
            this.slime = slime;
            this.setFlags(EnumSet.of(Goal.Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (AlliedSlimeHelper.isAlliedSlime(this.slime)) {
                return false;
            }
            int lastHurtTimestamp = this.slime.getLastHurtByMobTimestamp();
            LivingEntity attacker = this.slime.getLastHurtByMob();
            if (lastHurtTimestamp == this.timestamp || attacker == null) {
                return false;
            }
            if (attacker.getType() == EntityType.PLAYER && this.slime.level().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_UNIVERSAL_ANGER)) {
                return false;
            }
            if (AlliedSlimeHelper.shouldProtectTarget(this.slime, attacker)) {
                return false;
            }
            return this.canAttack(attacker, net.minecraft.world.entity.ai.targeting.TargetingConditions.DEFAULT);
        }

        @Override
        public void start() {
            this.slime.setTarget(this.slime.getLastHurtByMob());
            this.targetMob = this.slime.getTarget();
            this.timestamp = this.slime.getLastHurtByMobTimestamp();
            this.unseenMemoryTicks = 300;
            super.start();
        }
    }
}