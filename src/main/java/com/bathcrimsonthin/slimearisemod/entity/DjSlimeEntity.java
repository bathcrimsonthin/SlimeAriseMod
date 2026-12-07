package com.bathcrimsonthin.slimearisemod.entity;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import com.bathcrimsonthin.slimearisemod.config.SlimeAriseConfig;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.function.Consumer;

public class DjSlimeEntity extends Slime {

    private static final EntityDataAccessor<String> DATA_DISC_ID =
            SynchedEntityData.defineId(DjSlimeEntity.class, EntityDataSerializers.STRING);

    private static final double BUFF_RADIUS = 10.0D;
    private static final double CROWD_SEARCH_RADIUS = 24.0D;

    private static final ResourceLocation ADVANCEMENT_LISTEN_DJ =
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "listen_dj_slime");
    private static final ResourceLocation ADVANCEMENT_INSERT_DISC =
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "insert_dj_slime_disc");

    // 再帰召喚防止フラグ
    private static final ThreadLocal<Boolean> IS_SPAWNING_ENTOURAGE = ThreadLocal.withInitial(() -> false);

    // client 側から登録される音楽同期処理の受け口
    @Nullable
    public static Consumer<DjSlimeEntity> clientMusicTicker = null;

    public enum DjDiscTrack {
        CAT("minecraft:music_disc_cat", Items.MUSIC_DISC_CAT, SoundEvents.MUSIC_DISC_CAT, MobEffects.MOVEMENT_SPEED, 0, 0.15F),
        BLOCKS("minecraft:music_disc_blocks", Items.MUSIC_DISC_BLOCKS, SoundEvents.MUSIC_DISC_BLOCKS, MobEffects.DIG_SPEED, 0, 0.30F),
        CHIRP("minecraft:music_disc_chirp", Items.MUSIC_DISC_CHIRP, SoundEvents.MUSIC_DISC_CHIRP, MobEffects.JUMP, 1, 0.45F),
        MELLOHI("minecraft:music_disc_mellohi", Items.MUSIC_DISC_MELLOHI, SoundEvents.MUSIC_DISC_MELLOHI, MobEffects.REGENERATION, 0, 0.65F),
        PIGSTEP("minecraft:music_disc_pigstep", Items.MUSIC_DISC_PIGSTEP, SoundEvents.MUSIC_DISC_PIGSTEP, MobEffects.DAMAGE_BOOST, 0, 0.80F),
        STRAD("minecraft:music_disc_strad", Items.MUSIC_DISC_STRAD, SoundEvents.MUSIC_DISC_STRAD, MobEffects.DAMAGE_RESISTANCE, 0, 0.92F);

        public final String id;
        public final Item discItem;
        public final Holder<SoundEvent> sound;
        public final Holder<MobEffect> effect;
        public final int amplifier;
        public final float noteColor;

        DjDiscTrack(String id, Item discItem, Holder<SoundEvent> sound, Holder<MobEffect> effect, int amplifier, float noteColor) {
            this.id = id;
            this.discItem = discItem;
            this.sound = sound;
            this.effect = effect;
            this.amplifier = amplifier;
            this.noteColor = noteColor;
        }

        public static DjDiscTrack byId(String id) {
            for (DjDiscTrack track : values()) {
                if (track.id.equals(id)) {
                    return track;
                }
            }
            return CAT;
        }

        @Nullable
        public static DjDiscTrack byItem(Item item) {
            for (DjDiscTrack track : values()) {
                if (track.discItem == item) {
                    return track;
                }
            }
            return null;
        }
    }

    public DjSlimeEntity(EntityType<? extends Slime> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.45D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_DISC_ID, DjDiscTrack.CAT.id);
    }

    public DjDiscTrack getCurrentTrack() {
        return DjDiscTrack.byId(this.entityData.get(DATA_DISC_ID));
    }

    public void setCurrentTrack(DjDiscTrack track) {
        this.entityData.set(DATA_DISC_ID, track.id);
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        MobSpawnType spawnType, @Nullable SpawnGroupData spawnGroupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnType, spawnGroupData);
        int chosenSize = level.getRandom().nextBoolean() ? 2 : 3;
        this.setSize(chosenSize, true);

        DjDiscTrack[] tracks = DjDiscTrack.values();
        this.setCurrentTrack(tracks[level.getRandom().nextInt(tracks.length)]);

        // 自然スポーン時のみ、周囲にパーティー仲間のスライムたちを召喚（スポーンエッグやコマンドからは単独出現）
        if (!IS_SPAWNING_ENTOURAGE.get()
                && (spawnType == MobSpawnType.NATURAL || spawnType == MobSpawnType.CHUNK_GENERATION)) {
            spawnPartyEntourage(level, difficulty);
        }

        return data;
    }

    /**
     * DJスライムの周囲に3〜5体のスライムを召喚する
     */
    private void spawnPartyEntourage(ServerLevelAccessor levelAccessor, DifficultyInstance difficulty) {
        if (!(levelAccessor instanceof ServerLevel serverLevel)) {
            return;
        }

        List<EntityType<? extends Slime>> partyPool = List.of(
                EntityType.SLIME,
                EntityType.SLIME,
                ModEntities.RABBIT_SLIME,
                ModEntities.STONECUTTER_SLIME,
                ModEntities.PUFFERFISH_SLIME,
                ModEntities.BOMB_SLIME,
                ModEntities.CLOUD_SLIME,
                ModEntities.FARMLAND_SLIME
        );

        RandomSource random = serverLevel.getRandom();
        int guestCount = 3 + random.nextInt(3); // 3〜5体
        BlockPos center = this.blockPosition();

        IS_SPAWNING_ENTOURAGE.set(true);
        try {
            for (int i = 0; i < guestCount; i++) {
                for (int attempt = 0; attempt < 6; attempt++) {
                    double angle = random.nextDouble() * Math.PI * 2.0D;
                    double dist = 2.0D + random.nextDouble() * 3.5D;
                    int x = center.getX() + (int) Math.round(Math.cos(angle) * dist);
                    int z = center.getZ() + (int) Math.round(Math.sin(angle) * dist);

                    int y = findValidFloorY(serverLevel, x, center.getY(), z);
                    if (y == Integer.MIN_VALUE) {
                        continue;
                    }

                    EntityType<? extends Slime> chosenType = partyPool.get(random.nextInt(partyPool.size()));
                    Slime guest = chosenType.create(serverLevel);
                    if (guest == null) {
                        continue;
                    }

                    int guestSize = random.nextBoolean() ? 1 : 2;
                    guest.moveTo(x + 0.5D, y, z + 0.5D, random.nextFloat() * 360.0F, 0.0F);
                    guest.finalizeSpawn(serverLevel, difficulty, MobSpawnType.EVENT, null);
                    guest.setSize(guestSize, true);

                    if (serverLevel.noCollision(guest) && !serverLevel.containsAnyLiquid(guest.getBoundingBox())) {
                        serverLevel.addFreshEntity(guest);
                        break;
                    }
                }
            }
        } finally {
            IS_SPAWNING_ENTOURAGE.set(false);
        }
    }

    private int findValidFloorY(ServerLevel level, int x, int baseY, int z) {
        for (int dy = 0; dy <= 3; dy++) {
            int[] candidates = (dy == 0) ? new int[]{baseY} : new int[]{baseY + dy, baseY - dy};
            for (int y : candidates) {
                if (y <= level.getMinBuildHeight() + 1 || y >= level.getMaxBuildHeight() - 2) {
                    continue;
                }
                BlockPos pos = new BlockPos(x, y, z);
                BlockPos below = pos.below();
                if (level.getBlockState(below).isSolidRender(level, below)
                        && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                        && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
                    return y;
                }
            }
        }

        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (Math.abs(surfaceY - baseY) <= 5) {
            return surfaceY;
        }
        return Integer.MIN_VALUE;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.targetSelector.removeAllGoals(goal -> true);
        this.targetSelector.addGoal(1, new DjSlimeHurtByTargetGoal(this));
        this.goalSelector.addGoal(2, new MoveTowardCrowdGoal(this));
    }

    @Override
    protected boolean isDealsDamage() {
        return this.getTarget() != null && this.getTarget().isAlive() && !this.isTiny();
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.level().isClientSide) {
            if (this.tickCount % 40 == 0 && SlimeAriseConfig.get().behavior.allowDjSlimeMusicAura) {
                applyMusicBuffToNearby();
            }
        } else {
            if (clientMusicTicker != null) {
                clientMusicTicker.accept(this);
            }

            if (this.tickCount % 12 == 0) {
                DjDiscTrack track = this.getCurrentTrack();
                double px = this.getX() + (this.random.nextDouble() - 0.5D) * this.getBbWidth();
                double py = this.getY() + this.getBbHeight() + 0.25D;
                double pz = this.getZ() + (this.random.nextDouble() - 0.5D) * this.getBbWidth();
                this.level().addParticle(ParticleTypes.NOTE, px, py, pz, track.noteColor, 0.0D, 0.0D);
            }
        }
    }

    private void applyMusicBuffToNearby() {
        DjDiscTrack track = this.getCurrentTrack();
        AABB area = this.getBoundingBox().inflate(BUFF_RADIUS);
        List<LivingEntity> entities = this.level().getEntitiesOfClass(
                LivingEntity.class,
                area,
                entity -> entity.isAlive() && entity != this && !entity.isSpectator()
        );

        for (LivingEntity target : entities) {
            target.addEffect(new MobEffectInstance(
                    track.effect,
                    70,
                    track.amplifier,
                    true,
                    true
            ));
            if (target instanceof ServerPlayer serverPlayer) {
                grantAdvancement(serverPlayer, ADVANCEMENT_LISTEN_DJ);
            }
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        DjDiscTrack newTrack = DjDiscTrack.byItem(stack.getItem());
        if (newTrack != null) {
            if (!this.level().isClientSide) {
                if (newTrack != this.getCurrentTrack()) {
                    DjDiscTrack oldTrack = this.getCurrentTrack();
                    this.setCurrentTrack(newTrack);
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                        this.spawnAtLocation(oldTrack.discItem);
                    }
                    this.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8F, 1.2F);
                }
                if (player instanceof ServerPlayer serverPlayer) {
                    grantAdvancement(serverPlayer, ADVANCEMENT_INSERT_DISC);
                }
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        // 対応リスト外のレコードアイテムを差し込もうとした場合
        if (stack.has(DataComponents.JUKEBOX_PLAYABLE)) {
            if (!this.level().isClientSide) {
                player.displayClientMessage(
                        Component.translatable("entity.slimearisemod.dj_slime.dislike_disc"),
                        true
                );
                this.playSound(SoundEvents.VILLAGER_NO, 0.7F, 1.3F);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        return super.mobInteract(player, hand);
    }

    private static void grantAdvancement(ServerPlayer player, ResourceLocation advancementId) {
        if (player.getServer() == null) {
            return;
        }
        AdvancementHolder holder = player.getServer().getAdvancements().get(advancementId);
        if (holder != null) {
            var progress = player.getAdvancements().getOrStartProgress(holder);
            if (!progress.isDone()) {
                for (String criterion : progress.getRemainingCriteria()) {
                    player.getAdvancements().award(holder, criterion);
                }
            }
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource damageSource, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, damageSource, recentlyHit);

        if (!recentlyHit) {
            return;
        }

        int lootingLevel = 0;
        if (damageSource.getEntity() instanceof LivingEntity attacker) {
            var lootingHolder = level.registryAccess()
                    .lookupOrThrow(Registries.ENCHANTMENT)
                    .getOrThrow(Enchantments.LOOTING);
            lootingLevel = EnchantmentHelper.getItemEnchantmentLevel(lootingHolder, attacker.getMainHandItem());
        }

        float dropChance = Math.min(0.10F, 0.055F + lootingLevel * 0.015F);

        if (this.random.nextFloat() < dropChance) {
            this.spawnAtLocation(Blocks.JUKEBOX);
        }
        if (this.random.nextFloat() < dropChance) {
            this.spawnAtLocation(this.getCurrentTrack().discItem);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("DjDiscId", this.getCurrentTrack().id);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("DjDiscId")) {
            this.setCurrentTrack(DjDiscTrack.byId(tag.getString("DjDiscId")));
        }
    }

    @Override
    public void setSize(int size, boolean resetHealth) {
        super.setSize(size, resetHealth);
        this.refreshDimensions();
    }

    @Override
    protected @NotNull ParticleOptions getParticleType() {
        return ParticleTypes.ITEM_SLIME;
    }

    static class DjSlimeHurtByTargetGoal extends TargetGoal {
        private static final TargetingConditions HURT_BY_TARGETING =
                TargetingConditions.forCombat().ignoreLineOfSight().ignoreInvisibilityTesting();
        private int timestamp;

        public DjSlimeHurtByTargetGoal(DjSlimeEntity slime) {
            super(slime, true);
            this.setFlags(EnumSet.of(Goal.Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            int hurtTimestamp = this.mob.getLastHurtByMobTimestamp();
            LivingEntity attacker = this.mob.getLastHurtByMob();
            if (hurtTimestamp == this.timestamp || attacker == null || attacker == this.mob) {
                return false;
            }
            return this.canAttack(attacker, HURT_BY_TARGETING);
        }

        @Override
        public void start() {
            this.mob.setTarget(this.mob.getLastHurtByMob());
            this.targetMob = this.mob.getTarget();
            this.timestamp = this.mob.getLastHurtByMobTimestamp();
            this.unseenMemoryTicks = 300;
            super.start();
        }
    }

    static class MoveTowardCrowdGoal extends Goal {
        private final DjSlimeEntity slime;
        @Nullable
        private Vec3 crowdCenter;
        private int recalcCooldown;

        public MoveTowardCrowdGoal(DjSlimeEntity slime) {
            this.slime = slime;
            this.setFlags(EnumSet.of(Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (this.slime.getTarget() != null && this.slime.getTarget().isAlive()) {
                return false;
            }
            if (this.recalcCooldown > 0) {
                this.recalcCooldown--;
                return this.crowdCenter != null;
            }
            this.recalcCooldown = 30;
            this.crowdCenter = findDensestCrowdCenter();
            return this.crowdCenter != null;
        }

        @Override
        public boolean canContinueToUse() {
            return (this.slime.getTarget() == null || !this.slime.getTarget().isAlive())
                    && this.crowdCenter != null
                    && this.slime.distanceToSqr(this.crowdCenter) > 9.0D;
        }

        @Override
        public void tick() {
            if (this.recalcCooldown <= 0) {
                this.recalcCooldown = 30;
                this.crowdCenter = findDensestCrowdCenter();
            }
            if (this.crowdCenter == null) {
                return;
            }

            double dx = this.crowdCenter.x - this.slime.getX();
            double dz = this.crowdCenter.z - this.slime.getZ();
            float targetYaw = (float) (Math.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
            this.slime.setYRot(targetYaw);
            this.slime.yHeadRot = targetYaw;
            this.slime.yBodyRot = targetYaw;

            if (this.slime.getMoveControl() instanceof Slime.SlimeMoveControl moveControl) {
                moveControl.setDirection(targetYaw, false);
            }
        }

        @Nullable
        private Vec3 findDensestCrowdCenter() {
            AABB searchBox = this.slime.getBoundingBox().inflate(CROWD_SEARCH_RADIUS);
            List<LivingEntity> nearby = this.slime.level().getEntitiesOfClass(
                    LivingEntity.class,
                    searchBox,
                    e -> e.isAlive() && e != this.slime && !e.isSpectator()
            );

            if (nearby.size() < 3) {
                return null;
            }

            LivingEntity bestHub = null;
            int bestNeighbors = 0;

            for (LivingEntity candidate : nearby) {
                int count = 0;
                for (LivingEntity other : nearby) {
                    if (candidate.distanceToSqr(other) <= 64.0D) {
                        count++;
                    }
                }
                if (count > bestNeighbors) {
                    bestNeighbors = count;
                    bestHub = candidate;
                }
            }

            if (bestHub == null || bestNeighbors < 3) {
                return null;
            }

            double sumX = 0.0D;
            double sumY = 0.0D;
            double sumZ = 0.0D;
            int groupSize = 0;
            for (LivingEntity member : nearby) {
                if (bestHub.distanceToSqr(member) <= 64.0D) {
                    sumX += member.getX();
                    sumY += member.getY();
                    sumZ += member.getZ();
                    groupSize++;
                }
            }

            return new Vec3(sumX / groupSize, sumY / groupSize, sumZ / groupSize);
        }
    }
}