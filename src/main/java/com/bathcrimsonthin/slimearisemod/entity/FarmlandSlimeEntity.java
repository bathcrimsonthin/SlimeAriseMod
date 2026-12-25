package com.bathcrimsonthin.slimearisemod.entity;

import com.bathcrimsonthin.slimearisemod.advancement.ModCriteria;
import com.bathcrimsonthin.slimearisemod.config.SlimeAriseConfig;
import com.bathcrimsonthin.slimearisemod.effect.ModEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.TimeUtil;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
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
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

public class FarmlandSlimeEntity extends Slime implements NeutralMob {

    private static final EntityDataAccessor<Integer> DATA_REMAINING_ANGER_TIME =
            SynchedEntityData.defineId(FarmlandSlimeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_POTATO_AGE =
            SynchedEntityData.defineId(FarmlandSlimeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PURIFY_TICKS =
            SynchedEntityData.defineId(FarmlandSlimeEntity.class, EntityDataSerializers.INT);

    private static final UniformInt PERSISTENT_ANGER_TIME = TimeUtil.rangeOfSeconds(20, 39);
    private static final int BASE_GROWTH_INTERVAL = 50;
    private static final int PURIFY_DURATION_TICKS = 40;
    private static final float ENDURE_CHANCE = 0.5F; // 致命傷時に芋を食べて耐える確率（50%）

    @Nullable
    private UUID persistentAngerTarget;
    @Nullable
    private UUID purifierPlayerUuid;
    @Nullable
    private BlockPos targetCropPos;

    private int growthProgressTicks = 0;
    private int eatCooldownTicks = 0;
    private int cropScanCooldownTicks = 0;

    public FarmlandSlimeEntity(EntityType<? extends Slime> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.26D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_REMAINING_ANGER_TIME, 0);
        builder.define(DATA_POTATO_AGE, 2);
        builder.define(DATA_PURIFY_TICKS, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new SlimeAttackGoal(this));
        this.goalSelector.addGoal(3, new SeekPotatoInterestGoal(this));
        this.goalSelector.addGoal(4, new SlimeRandomDirectionGoal(this));
        this.goalSelector.addGoal(5, new SlimeKeepOnJumpingGoal(this));

        this.targetSelector.addGoal(1, new SlimeHurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, this::isAngryAt));
        this.targetSelector.addGoal(3, new ResetUniversalAngerTargetGoal<>(this, false));
    }

    @Override
    public void setSize(int size, boolean resetHealth) {
        super.setSize(size, resetHealth);
        double maxHealth = (double) (size * size);
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealth);
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue((double) size);
        if (resetHealth) {
            this.setHealth((float) maxHealth);
        }
    }

    public int getPotatoAge() {
        return Mth.clamp(this.entityData.get(DATA_POTATO_AGE), 0, 7);
    }

    public void setPotatoAge(int age) {
        this.entityData.set(DATA_POTATO_AGE, Mth.clamp(age, 0, 7));
    }

    public int getPurifyTicks() {
        return this.entityData.get(DATA_PURIFY_TICKS);
    }

    private void setPurifyTicks(int ticks) {
        this.entityData.set(DATA_PURIFY_TICKS, Math.max(0, ticks));
    }

    public static boolean isTemptingPotatoItem(ItemStack stack) {
        return stack.is(Items.POTATO) || stack.is(Items.BAKED_POTATO) || stack.is(Items.POISONOUS_POTATO);
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            this.updatePersistentAnger(serverLevel, true);

            // 怒りが収まった場合にターゲットが残っていれば解除
            LivingEntity currentTarget = this.getTarget();
            if (currentTarget != null && (!currentTarget.isAlive()
                    || !this.canAttack(currentTarget)
                    || AlliedSlimeHelper.shouldProtectTarget(this, currentTarget)
                    || (!AlliedSlimeHelper.isAlliedSlime(this) && !this.isAngry()))) {
                this.setTarget(null);
            }

            if (this.eatCooldownTicks > 0) {
                this.eatCooldownTicks--;
            }

            // 1. 毒ジャガイモの浄化処理
            this.tickPoisonPotatoPurification(serverLevel);

            // 2. 内部ポテトの成長処理
            this.tickPotatoGrowth(serverLevel);

            // 3. 生存中で体力が減っていて内部ポテトが育っている場合、食べて回復
            if (this.isAlive()
                    && this.eatCooldownTicks <= 0
                    && this.getHealth() < this.getMaxHealth()
                    && this.getPotatoAge() >= 4) {
                this.eatInnerPotatoToHeal(serverLevel, false);
            }

            // 4. 周囲の耕地の湿潤維持 ＋ 「土壌の加護（踏み荒らし防止）」付与
            if (!this.isTiny() && this.tickCount % 10 == 0) {
                this.maintainNearbyFarmlandAndAura(serverLevel);
            }

            // 5. 育ちきったポテトへの接近とつまみ食い・植え直し
            if (!this.isTiny() && SlimeAriseConfig.get().behavior.allowFarmlandSlimeNibbleReplant) {
                this.tickNibbleAndReplant(serverLevel);
            }
        } else if (this.level().isClientSide) {
            if (this.getPurifyTicks() > 0) {
                this.level().addParticle(
                        ParticleTypes.HAPPY_VILLAGER,
                        this.getRandomX(0.5D),
                        this.getY(0.65D),
                        this.getRandomZ(0.5D),
                        0.0D, 0.04D, 0.0D
                );
            }
            if (this.isOnFire() && this.random.nextInt(3) == 0) {
                this.level().addParticle(
                        ParticleTypes.SMOKE,
                        this.getRandomX(0.35D),
                        this.getY(0.65D),
                        this.getRandomZ(0.35D),
                        0.0D, 0.03D, 0.0D
                );
            }
            if (this.random.nextInt(10) == 0) {
                this.level().addParticle(
                        ParticleTypes.SPLASH,
                        this.getRandomX(0.45D),
                        this.getY() + 0.05D,
                        this.getRandomZ(0.45D),
                        0.0D, 0.02D, 0.0D
                );
            }
        }
    }

    /**
     * 致命傷を受けたとき、芋が育っていてクールダウンが終わっていれば
     * 確率で (1) 芋を食べて耐える / (2) 回復せずにそのまま倒される を選ぶ
     */
    @Override
    public void die(DamageSource damageSource) {
        if (!this.level().isClientSide
                && this.level() instanceof ServerLevel serverLevel
                && !damageSource.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && this.eatCooldownTicks <= 0
                && this.getPotatoAge() >= 4
                && this.random.nextFloat() < ENDURE_CHANCE) {
            this.eatInnerPotatoToHeal(serverLevel, true);
            this.deathTime = 0;
            return;
        }
        super.die(damageSource);
    }

    /**
     * 敵対状態（ターゲット保持中または怒り状態）かつ最小サイズでない場合のみ接触ダメージを与える
     */
    @Override
    protected boolean isDealsDamage() {
        if (this.isTiny()) {
            return false;
        }
        return this.getTarget() != null || this.isAngry();
    }

    /**
     * 敵対していないプレイヤーには接触攻撃を行わない
     */
    @Override
    public void playerTouch(Player player) {
        if (this.isDealsDamage() && (this.getTarget() == player || this.isAngryAt(player))) {
            this.dealDamage(player);
        }
    }

    /**
     * 右クリックでジャガイモ・ベイクドポテトを与えると回復、毒ジャガイモを与えると浄化開始
     */
    @Override
    protected @NotNull InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        // 1. 通常のジャガイモ / ベイクドポテト：おやつとして食べて体力回復＋喜ぶ
        if (stack.is(Items.POTATO) || stack.is(Items.BAKED_POTATO)) {
            if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
                boolean isBaked = stack.is(Items.BAKED_POTATO);
                float healAmount = isBaked ? 6.0F : 3.0F;
                this.heal(healAmount);

                if (this.getPotatoAge() < 7) {
                    this.setPotatoAge(Math.min(7, this.getPotatoAge() + (isBaked ? 2 : 1)));
                }
                // 怒り状態だった場合は鎮める
                if (this.isAngryAt(player) || this.getTarget() == player) {
                    this.stopBeingAngry();
                    this.setTarget(null);
                }

                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }

                serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 1.0F, 1.05F);
                serverLevel.sendParticles(
                        new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(isBaked ? Items.BAKED_POTATO : Items.POTATO)),
                        this.getX(), this.getY(0.6D), this.getZ(),
                        10, 0.22D, 0.22D, 0.22D, 0.08D
                );
                serverLevel.sendParticles(
                        ParticleTypes.HEART,
                        this.getX(), this.getY(0.9D), this.getZ(),
                        4, 0.25D, 0.15D, 0.25D, 0.0D
                );
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        // 2. 青白い毒ジャガイモ：食べさせて浄化開始
        if (stack.is(Items.POISONOUS_POTATO) && this.getPurifyTicks() <= 0) {
            if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                this.setPurifyTicks(PURIFY_DURATION_TICKS);
                this.purifierPlayerUuid = player.getUUID();

                serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 1.0F, 0.85F);
                serverLevel.sendParticles(
                        new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.POISONOUS_POTATO)),
                        this.getX(), this.getY(0.6D), this.getZ(),
                        10, 0.22D, 0.22D, 0.22D, 0.08D
                );
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        return super.mobInteract(player, hand);
    }

    /**
     * 毒ジャガイモの浄化完了時に普通のジャガイモを吐き出して進捗付与
     */
    private void tickPoisonPotatoPurification(ServerLevel level) {
        int ticks = this.getPurifyTicks();
        if (ticks <= 0) {
            return;
        }
        ticks--;
        this.setPurifyTicks(ticks);

        if (ticks == 0) {
            ItemStack purified = new ItemStack(this.isOnFire() ? Items.BAKED_POTATO : Items.POTATO, 1);
            Vec3 look = this.getLookAngle();
            ItemEntity drop = new ItemEntity(
                    level,
                    this.getX() + look.x * 0.4D,
                    this.getY(0.5D),
                    this.getZ() + look.z * 0.4D,
                    purified
            );
            drop.setDeltaMovement(look.x * 0.18D, 0.22D, look.z * 0.18D);
            level.addFreshEntity(drop);

            level.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.PLAYER_BURP, SoundSource.NEUTRAL, 0.8F, 1.25F);
            level.sendParticles(
                    ParticleTypes.HEART,
                    this.getX(), this.getY(0.9D), this.getZ(),
                    3, 0.2D, 0.15D, 0.2D, 0.0D
            );

            if (this.purifierPlayerUuid != null) {
                ServerPlayer purifier = level.getServer().getPlayerList().getPlayer(this.purifierPlayerUuid);
                if (purifier != null) {
                    ModCriteria.FARMLAND_SLIME_PURIFY_POISON_POTATO.trigger(purifier);
                }
                this.purifierPlayerUuid = null;
            }
        }
    }

    private void tickPotatoGrowth(ServerLevel level) {
        int currentAge = this.getPotatoAge();
        if (currentAge >= 7) {
            this.growthProgressTicks = 0;
            return;
        }

        int speedMultiplier = 1;
        if (level.isRainingAt(this.blockPosition())) {
            speedMultiplier += 1;
        }

        this.growthProgressTicks += speedMultiplier;
        if (this.growthProgressTicks >= BASE_GROWTH_INTERVAL) {
            this.growthProgressTicks = 0;
            this.setPotatoAge(currentAge + 1);
        }
    }

    private void eatInnerPotatoToHeal(ServerLevel level, boolean enduring) {
        int age = this.getPotatoAge();
        float healAmount = 2.0F + age * 1.25F;
        if (enduring) {
            // HPが0以下のときは LivingEntity#heal() が効かないため setHealth で直接復帰する
            this.setHealth(Math.min(this.getMaxHealth(), Math.max(1.0F, healAmount)));
        } else {
            this.heal(healAmount);
        }
        this.setPotatoAge(0);
        this.growthProgressTicks = 0;
        this.eatCooldownTicks = 30;

        ItemStack eatenItem = new ItemStack(this.isOnFire() ? Items.BAKED_POTATO : Items.POTATO);
        level.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.9F, 1.0F);
        level.sendParticles(
                new ItemParticleOption(ParticleTypes.ITEM, eatenItem),
                this.getX(), this.getY(0.55D), this.getZ(),
                16, 0.28D, 0.28D, 0.28D, 0.1D
        );
        level.sendParticles(
                ParticleTypes.HEART,
                this.getX(), this.getY(0.85D), this.getZ(),
                6, 0.45D, 0.3D, 0.45D, 0.05D
        );
        level.sendParticles(
                ParticleTypes.HAPPY_VILLAGER,
                this.getX(), this.getY(0.65D), this.getZ(),
                8, 0.4D, 0.3D, 0.4D, 0.05D
        );
    }

    /**
     * 周囲の既存耕地を乾燥させず湿潤に保ち、近くのモブ・プレイヤーに「土壌の加護（踏み荒らし防止）」を付与する
     */
    private void maintainNearbyFarmlandAndAura(ServerLevel level) {
        if (!SlimeAriseConfig.get().behavior.allowFarmlandSlimeSoilProtection) {
            return;
        }

        int radius = (this.getSize() >= 4) ? 6 : 4;
        BlockPos center = this.blockPosition();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.is(Blocks.FARMLAND) && state.getValue(FarmBlock.MOISTURE) < FarmBlock.MAX_MOISTURE) {
                        level.setBlock(pos, state.setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE), 2);
                    }
                }
            }
        }

        // 周囲のモブ・プレイヤーに「土壌の加護（踏み荒らし無効）」バフを付与
        List<LivingEntity> nearbyEntities = level.getEntitiesOfClass(
                LivingEntity.class,
                this.getBoundingBox().inflate(radius),
                e -> e.isAlive() && !(e instanceof FarmlandSlimeEntity)
        );
        for (LivingEntity entity : nearbyEntities) {
            entity.addEffect(new MobEffectInstance(ModEffects.SOIL_PROTECTION, 60, 0, true, false, true));
        }
    }

    /**
     * 育ちきったポテト(age == 7)に近づき、1個つまみ食いして毒ジャガイモなしの残りをドロップ＆植え直し
     */
    private void tickNibbleAndReplant(ServerLevel level) {
        if (this.eatCooldownTicks > 0) {
            return;
        }

        if (this.targetCropPos != null && !isMaturePotatoAt(level, this.targetCropPos)) {
            this.targetCropPos = null;
        }

        if (this.targetCropPos == null) {
            if (this.cropScanCooldownTicks > 0) {
                this.cropScanCooldownTicks--;
                return;
            }
            this.cropScanCooldownTicks = 20;
            this.targetCropPos = findNearestMaturePotato(level);
        }

        if (this.targetCropPos == null) {
            return;
        }

        double reach = 1.15D + this.getSize() * 0.35D;
        Vec3 targetCenter = Vec3.atBottomCenterOf(this.targetCropPos);
        if (this.position().distanceToSqr(targetCenter) <= reach * reach) {
            BlockPos cropPos = this.targetCropPos;
            this.targetCropPos = null;
            this.eatCooldownTicks = 30;

            // 1. 1個つまみ食いして回復＆内部ポテトを成長させる
            this.heal(2.0F);
            if (this.getPotatoAge() < 7) {
                this.setPotatoAge(this.getPotatoAge() + 1);
            }

            // 2. 植え直し（AGE = 0）
            level.setBlock(cropPos, Blocks.POTATOES.defaultBlockState().setValue(CropBlock.AGE, 0), 3);

            // 3. 通常の収量(1〜4個)からつまみ食い分1個を引いた量(1〜3個)をドロップ（毒ジャガイモは一切出さない）
            int vanillaRoll = 1 + this.random.nextInt(4);
            int dropCount = Math.max(1, vanillaRoll - 1);
            ItemStack dropStack = new ItemStack(this.isOnFire() ? Items.BAKED_POTATO : Items.POTATO, dropCount);
            ItemEntity itemEntity = new ItemEntity(
                    level,
                    cropPos.getX() + 0.5D,
                    cropPos.getY() + 0.35D,
                    cropPos.getZ() + 0.5D,
                    dropStack
            );
            itemEntity.setDefaultPickUpDelay();
            level.addFreshEntity(itemEntity);

            // 4. 演出＆進捗「天使のわけまえ」付与
            level.playSound(null, cropPos, SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.9F, 1.1F);
            level.playSound(null, cropPos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 0.75F, 1.0F);
            level.sendParticles(
                    new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.POTATO)),
                    cropPos.getX() + 0.5D, cropPos.getY() + 0.35D, cropPos.getZ() + 0.5D,
                    8, 0.2D, 0.15D, 0.2D, 0.06D
            );
            level.sendParticles(
                    ParticleTypes.HEART,
                    this.getX(), this.getY(0.85D), this.getZ(),
                    2, 0.2D, 0.1D, 0.2D, 0.0D
            );

            for (ServerPlayer nearbyPlayer : level.getEntitiesOfClass(
                    ServerPlayer.class, new AABB(cropPos).inflate(10.0D))) {
                ModCriteria.FARMLAND_SLIME_NIBBLE_REPLANT.trigger(nearbyPlayer);
            }
        }
    }

    private static boolean isMaturePotatoAt(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(Blocks.POTATOES) && state.getValue(CropBlock.AGE) >= 7;
    }

    @Nullable
    private BlockPos findNearestMaturePotato(ServerLevel level) {
        int radius = (this.getSize() >= 4) ? 10 : 8;
        BlockPos origin = this.blockPosition();
        BlockPos bestPos = null;
        double bestDistSqr = Double.MAX_VALUE;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    if (isMaturePotatoAt(level, pos)) {
                        double d = this.distanceToSqr(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
                        if (d < bestDistSqr) {
                            bestDistSqr = d;
                            bestPos = pos;
                        }
                    }
                }
            }
        }
        return bestPos;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean result = super.hurt(source, amount);
        if (result && !this.level().isClientSide) {
            Entity attacker = source.getEntity();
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
        this.setRemainingPersistentAngerTime(PERSISTENT_ANGER_TIME.sample(this.random));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        this.addPersistentAngerSaveData(compound);
        compound.putInt("PotatoAge", this.getPotatoAge());
        compound.putInt("GrowthProgress", this.growthProgressTicks);
        compound.putInt("PurifyTicks", this.getPurifyTicks());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.readPersistentAngerSaveData(this.level(), compound);
        if (compound.contains("PotatoAge")) {
            this.setPotatoAge(compound.getInt("PotatoAge"));
        }
        this.growthProgressTicks = compound.getInt("GrowthProgress");
        if (compound.contains("PurifyTicks")) {
            this.setPurifyTicks(compound.getInt("PurifyTicks"));
        }
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType spawnType, @Nullable SpawnGroupData spawnGroupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
        this.setPotatoAge(this.random.nextInt(5));
        return data;
    }

    @Override
    protected @NotNull ParticleOptions getParticleType() {
        return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.FARMLAND.defaultBlockState());
    }

    // --- AIゴール群 ---

    /**
     * 非戦闘時に「ポテトを持ったプレイヤー」または「育ちきったポテト作物」へ近づくAI
     */
    private static class SeekPotatoInterestGoal extends Goal {
        private final FarmlandSlimeEntity slime;
        @Nullable
        private Player temptingPlayer;

        public SeekPotatoInterestGoal(FarmlandSlimeEntity slime) {
            this.slime = slime;
            this.setFlags(EnumSet.of(Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (this.slime.getTarget() != null || this.slime.isTiny()) {
                return false;
            }
            this.temptingPlayer = this.findTemptingPlayer();
            if (this.temptingPlayer != null) {
                return true;
            }
            return this.slime.targetCropPos != null;
        }

        @Override
        public boolean canContinueToUse() {
            if (this.slime.getTarget() != null) {
                return false;
            }
            if (this.temptingPlayer != null && this.isHoldingPotato(this.temptingPlayer)
                    && this.slime.distanceToSqr(this.temptingPlayer) <= 144.0D) {
                return true;
            }
            this.temptingPlayer = this.findTemptingPlayer();
            return this.temptingPlayer != null || this.slime.targetCropPos != null;
        }

        @Override
        public void tick() {
            if (this.temptingPlayer != null) {
                this.slime.lookAt(this.temptingPlayer, 15.0F, 15.0F);
                ((Slime.SlimeMoveControl) this.slime.getMoveControl()).setDirection(this.slime.getYRot(), false);
                return;
            }
            if (this.slime.targetCropPos != null) {
                BlockPos pos = this.slime.targetCropPos;
                double dx = (pos.getX() + 0.5D) - this.slime.getX();
                double dz = (pos.getZ() + 0.5D) - this.slime.getZ();
                float targetYaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
                this.slime.setYRot(targetYaw);
                this.slime.yHeadRot = targetYaw;
                this.slime.yBodyRot = targetYaw;
                ((Slime.SlimeMoveControl) this.slime.getMoveControl()).setDirection(targetYaw, false);
            }
        }

        @Nullable
        private Player findTemptingPlayer() {
            List<Player> players = this.slime.level().getEntitiesOfClass(
                    Player.class,
                    this.slime.getBoundingBox().inflate(10.0D),
                    p -> p.isAlive() && !p.isSpectator() && this.isHoldingPotato(p)
            );
            return players.stream()
                    .min(Comparator.comparingDouble(this.slime::distanceToSqr))
                    .orElse(null);
        }

        private boolean isHoldingPotato(Player player) {
            return isTemptingPotatoItem(player.getMainHandItem()) || isTemptingPotatoItem(player.getOffhandItem());
        }
    }

    private static class SlimeAttackGoal extends Goal {
        private final FarmlandSlimeEntity slime;
        private int growTiredTimer;

        public SlimeAttackGoal(FarmlandSlimeEntity slime) {
            this.slime = slime;
            this.setFlags(EnumSet.of(Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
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
        private final FarmlandSlimeEntity slime;
        private float chosenDegrees;
        private int nextRandomizeTime;

        public SlimeRandomDirectionGoal(FarmlandSlimeEntity slime) {
            this.slime = slime;
            this.setFlags(EnumSet.of(Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return this.slime.getTarget() == null
                    && this.slime.targetCropPos == null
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
        private final FarmlandSlimeEntity slime;

        public SlimeKeepOnJumpingGoal(FarmlandSlimeEntity slime) {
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

    private static class SlimeHurtByTargetGoal extends TargetGoal {
        private final FarmlandSlimeEntity slime;
        private int timestamp;

        public SlimeHurtByTargetGoal(FarmlandSlimeEntity slime) {
            super(slime, true);
            this.slime = slime;
            this.setFlags(EnumSet.of(Goal.Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            int lastHurtTimestamp = this.slime.getLastHurtByMobTimestamp();
            LivingEntity attacker = this.slime.getLastHurtByMob();
            if (lastHurtTimestamp == this.timestamp || attacker == null) {
                return false;
            }
            if (attacker.getType() == EntityType.PLAYER
                    && this.slime.level().getGameRules().getBoolean(GameRules.RULE_UNIVERSAL_ANGER)) {
                return false;
            }
            if (AlliedSlimeHelper.shouldProtectTarget(this.slime, attacker)) {
                return false;
            }
            return this.canAttack(attacker, TargetingConditions.DEFAULT);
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