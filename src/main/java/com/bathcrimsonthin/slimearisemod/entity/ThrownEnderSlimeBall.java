package com.bathcrimsonthin.slimearisemod.entity;

import com.bathcrimsonthin.slimearisemod.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

public class ThrownEnderSlimeBall extends ThrowableItemProjectile {

    private static final int MAX_BOUNCES = 2;
    private static final double[] BOUNCE_SPEED_MULTIPLIERS = {1.05D, 1.08D};
    private static final double MAX_SPEED = 1.35D;

    private int bounceCount = 0;
    @Nullable
    private Vec3 lastSafePos = null;

    public ThrownEnderSlimeBall(EntityType<? extends ThrownEnderSlimeBall> entityType, Level level) {
        super(entityType, level);
    }

    public ThrownEnderSlimeBall(Level level, LivingEntity shooter) {
        super(ModEntities.ENDER_SLIME_BALL, shooter, level);
    }

    public ThrownEnderSlimeBall(Level level, double x, double y, double z) {
        super(ModEntities.ENDER_SLIME_BALL, x, y, z, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.ENDER_SLIME_BALL;
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        if (target == this.getOwner() && this.tickCount < 5) {
            return false;
        }
        return super.canHitEntity(target);
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) {
            this.level().addParticle(
                    ParticleTypes.PORTAL,
                    this.getX(),
                    this.getY(),
                    this.getZ(),
                    (this.random.nextDouble() - 0.5D) * 0.2D,
                    (this.random.nextDouble() - 0.5D) * 0.2D,
                    (this.random.nextDouble() - 0.5D) * 0.2D
            );
            return;
        }

        if (this.isRemoved()) {
            return;
        }

        // 足元バウンド直後など、細いレイキャストをすり抜けやすい近接接触をAABB重なり判定で補完する
        if (this.tickCount >= 2 && this.trySwapWithOverlappingEntity(0.18D)) {
            return;
        }

        if (this.bounceCount >= MAX_BOUNCES && this.getDeltaMovement().lengthSqr() < 0.0025D) {
            // 2回バウンド後に勢いが完全に止まった場合の安全発火
            this.squishAndSafeTeleport(this.position());
        }
    }

    /**
     * アイテム再使用による「引き寄せ即ワープ」（安全補正なしで現在位置へ即テレポート）
     */
    public void warpOwnerImmediately() {
        if (this.isRemoved() || this.level().isClientSide) {
            return;
        }
        Vec3 dest = this.position();
        this.playSquishEffects(dest);
        this.teleportEntityTo(this.getOwner(), dest);
        this.discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);

        if (this.level().isClientSide || this.isRemoved()) {
            return;
        }

        if (this.bounceCount < MAX_BOUNCES) {
            double boost = BOUNCE_SPEED_MULTIPLIERS[Math.min(this.bounceCount, BOUNCE_SPEED_MULTIPLIERS.length - 1)];
            this.bounceCount++;

            Direction direction = result.getDirection();
            Vec3 hitPos = result.getLocation();
            Vec3 normal = Vec3.atLowerCornerOf(direction.getNormal());

            // 同一面への連続判定を防ぐため法線方向へわずかにオフセット
            Vec3 bounceOrigin = hitPos.add(normal.scale(0.05D));
            this.setPos(bounceOrigin.x, bounceOrigin.y, bounceOrigin.z);

            // バウンド地点付近が安全であれば退避用座標として記録する
            if (this.level() instanceof ServerLevel serverLevel) {
                Vec3 safeAtBounce = this.findSafePositionNear(serverLevel, bounceOrigin, 2, 2);
                if (safeAtBounce != null) {
                    this.lastSafePos = safeAtBounce;
                }
            }

            Vec3 motion = this.getDeltaMovement();
            double vx = motion.x;
            double vy = motion.y;
            double vz = motion.z;

            switch (direction.getAxis()) {
                case X -> {
                    vx = -vx * boost;
                    vy *= 1.02D;
                    vz *= 1.02D;
                }
                case Y -> {
                    vy = Math.max(Math.abs(vy) * 0.95D, 0.22D);
                    vx *= boost;
                    vz *= boost;
                }
                case Z -> {
                    vz = -vz * boost;
                    vx *= 1.02D;
                    vy *= 1.02D;
                }
            }

            Vec3 nextMotion = new Vec3(vx, vy, vz);
            if (nextMotion.lengthSqr() > MAX_SPEED * MAX_SPEED) {
                nextMotion = nextMotion.normalize().scale(MAX_SPEED);
            }

            this.setDeltaMovement(nextMotion);
            float pitch = 1.05F + this.bounceCount * 0.15F;
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.85F, pitch);

            // モブの足元でバウンドした瞬間にモブの当たり判定へ触れている場合は即座に入れ替える
            this.trySwapWithOverlappingEntity(0.30D);
        } else {
            this.squishAndSafeTeleport(result.getLocation());
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);

        Entity target = result.getEntity();
        target.hurt(this.damageSources().thrown(this, this.getOwner()), 0.0F);

        if (this.level().isClientSide || this.isRemoved()) {
            return;
        }

        Entity owner = this.getOwner();
        if (owner instanceof LivingEntity livingOwner && target instanceof LivingEntity livingTarget
                && livingOwner != livingTarget && this.canSwapWith(livingOwner, livingTarget)) {
            this.swapPositions(livingOwner, livingTarget);
            return;
        }

        // スワップ対象外（大型ボス・非生物など）に当たった場合は従来通りバウンド
        if (this.bounceCount < MAX_BOUNCES) {
            this.bounceCount++;
            Vec3 motion = this.getDeltaMovement();
            this.setDeltaMovement(-motion.x * 0.65D, Math.abs(motion.y) * 0.55D + 0.18D, -motion.z * 0.65D);
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.8F, 1.1F);
        } else {
            this.squishAndSafeTeleport(result.getLocation());
        }
    }

    private boolean trySwapWithOverlappingEntity(double expand) {
        if (!(this.getOwner() instanceof LivingEntity livingOwner) || !livingOwner.isAlive()) {
            return false;
        }

        AABB checkBox = this.getBoundingBox().inflate(expand);
        List<LivingEntity> candidates = this.level().getEntitiesOfClass(
                LivingEntity.class,
                checkBox,
                entity -> entity != livingOwner && this.canSwapWith(livingOwner, entity)
        );
        if (candidates.isEmpty()) {
            return false;
        }

        candidates.sort(Comparator.comparingDouble(this::distanceToSqr));
        LivingEntity closest = candidates.get(0);
        closest.hurt(this.damageSources().thrown(this, livingOwner), 0.0F);
        this.swapPositions(livingOwner, closest);
        return true;
    }

    private boolean canSwapWith(LivingEntity owner, LivingEntity target) {
        if (!target.isAlive() || target instanceof KingSlimeEntity || !target.canUsePortal(false)) {
            return false;
        }
        if (owner.isPassengerOfSameVehicle(target)) {
            return false;
        }
        // 地形埋まりを防ぐため極端に巨大なモブは入れ替え対象外にする
        return target.getBbWidth() <= 2.0F && target.getBbHeight() <= 3.5F;
    }

    private void swapPositions(LivingEntity owner, LivingEntity target) {
        if (this.isRemoved() || owner.level() != target.level()) {
            return;
        }

        Vec3 ownerPos = owner.position();
        Vec3 targetPos = target.position();

        this.playSquishEffects(targetPos);
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ParticleTypes.PORTAL,
                    ownerPos.x,
                    ownerPos.y + 0.8D,
                    ownerPos.z,
                    24,
                    0.35D,
                    0.6D,
                    0.35D,
                    0.15D
            );
            serverLevel.sendParticles(
                    ParticleTypes.ITEM_SLIME,
                    targetPos.x,
                    targetPos.y + 0.5D,
                    targetPos.z,
                    16,
                    0.35D,
                    0.35D,
                    0.35D,
                    0.08D
            );
        }

        this.teleportEntityTo(owner, targetPos);
        this.teleportEntityTo(target, ownerPos);
        this.discard();
    }

    /**
     * 最終バウンド完了時の自動テレポート（溶岩・窒息・奈落を検知して安全な場所へ補正する）
     */
    private void squishAndSafeTeleport(Vec3 destination) {
        if (this.isRemoved()) {
            return;
        }

        this.playSquishEffects(destination);

        Entity owner = this.getOwner();
        if (owner != null && this.level() instanceof ServerLevel serverLevel) {
            Vec3 safeDestination = this.resolveSafeDestination(serverLevel, destination);
            if (safeDestination != null) {
                this.teleportEntityTo(owner, safeDestination);
            } else if (owner instanceof ServerPlayer serverPlayer) {
                serverPlayer.displayClientMessage(
                        Component.translatable("item.slimearisemod.ender_slime_ball.unsafe").withStyle(ChatFormatting.YELLOW),
                        true
                );
            }
        }

        this.discard();
    }

    @Nullable
    private Vec3 resolveSafeDestination(ServerLevel level, Vec3 rawDestination) {
        if (this.isSafeTeleportLocation(level, rawDestination)) {
            return rawDestination;
        }

        // 1. 着地点の周囲（半径4ブロック、上下3ブロック）から安全な足場を探す
        Vec3 nearbySafe = this.findSafePositionNear(level, rawDestination, 4, 3);
        if (nearbySafe != null) {
            return nearbySafe;
        }

        // 2. 溶岩海などで周囲に足場がない場合は、直前にバウンドした安全な座標へ戻す（初期位置には戻さない）
        if (this.lastSafePos != null && this.isSafeTeleportLocation(level, this.lastSafePos)) {
            return this.lastSafePos;
        }

        return null;
    }

    @Nullable
    private Vec3 findSafePositionNear(ServerLevel level, Vec3 center, int horizontalRadius, int verticalRadius) {
        int cx = (int) Math.floor(center.x);
        int cy = (int) Math.floor(center.y);
        int cz = (int) Math.floor(center.z);

        Vec3 bestPos = null;
        double bestDistSqr = Double.MAX_VALUE;

        for (int dy = -verticalRadius; dy <= verticalRadius; dy++) {
            for (int dx = -horizontalRadius; dx <= horizontalRadius; dx++) {
                for (int dz = -horizontalRadius; dz <= horizontalRadius; dz++) {
                    Vec3 candidate = new Vec3(cx + dx + 0.5D, cy + dy, cz + dz + 0.5D);
                    double distSqr = candidate.distanceToSqr(center);
                    if (distSqr < bestDistSqr && this.isSafeTeleportLocation(level, candidate)) {
                        bestDistSqr = distSqr;
                        bestPos = candidate;
                    }
                }
            }
        }
        return bestPos;
    }

    private boolean isSafeTeleportLocation(ServerLevel level, Vec3 pos) {
        if (pos.y < level.getMinBuildHeight() + 1 || pos.y > level.getMaxBuildHeight() - 2) {
            return false;
        }

        // プレイヤーサイズの当たり判定（幅0.6・高さ1.8）でブロック埋まりをチェック
        AABB playerBox = new AABB(
                pos.x - 0.3D, pos.y + 0.02D, pos.z - 0.3D,
                pos.x + 0.3D, pos.y + 1.78D, pos.z + 0.3D
        );
        if (!level.noCollision(playerBox)) {
            return false;
        }

        BlockPos feetPos = BlockPos.containing(pos.x, pos.y + 0.1D, pos.z);
        BlockPos headPos = feetPos.above();
        if (this.isHazardousBlock(level.getBlockState(feetPos)) || this.isHazardousBlock(level.getBlockState(headPos))) {
            return false;
        }

        // 足元から10ブロック以内に安全な地面（または水）があるか確認（奈落・高空落下を防止）
        for (int depth = 1; depth <= 10; depth++) {
            BlockPos belowPos = feetPos.below(depth);
            if (belowPos.getY() < level.getMinBuildHeight()) {
                return false;
            }
            BlockState belowState = level.getBlockState(belowPos);
            if (this.isHazardousBlock(belowState)) {
                return false;
            }
            if (!belowState.getCollisionShape(level, belowPos).isEmpty()
                    || belowState.getFluidState().is(FluidTags.WATER)) {
                return true;
            }
        }

        return false;
    }

    private boolean isHazardousBlock(BlockState state) {
        if (state.getFluidState().is(FluidTags.LAVA)) {
            return true;
        }
        return state.is(BlockTags.FIRE)
                || state.is(Blocks.MAGMA_BLOCK)
                || state.is(Blocks.CACTUS)
                || state.is(Blocks.POWDER_SNOW)
                || state.is(Blocks.CAMPFIRE)
                || state.is(Blocks.SOUL_CAMPFIRE)
                || state.is(Blocks.WITHER_ROSE);
    }

    private void teleportEntityTo(@Nullable Entity entity, Vec3 destination) {
        if (entity == null) {
            return;
        }

        if (entity instanceof ServerPlayer serverPlayer) {
            if (serverPlayer.connection.isAcceptingMessages() && serverPlayer.level() == this.level() && !serverPlayer.isSleeping()) {
                if (serverPlayer.isPassenger()) {
                    serverPlayer.dismountTo(destination.x, destination.y, destination.z);
                } else {
                    serverPlayer.teleportTo(destination.x, destination.y, destination.z);
                }
                serverPlayer.resetFallDistance();
                this.level().playSound(null, destination.x, destination.y, destination.z,
                        SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
        } else {
            if (entity.isPassenger()) {
                entity.stopRiding();
            }
            entity.teleportTo(destination.x, destination.y, destination.z);
            entity.resetFallDistance();
            this.level().playSound(null, destination.x, destination.y, destination.z,
                    SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 0.85F, 1.1F);
        }
    }

    private void playSquishEffects(Vec3 pos) {
        this.level().broadcastEntityEvent(this, EntityEvent.DEATH);
        this.level().playSound(null, pos.x, pos.y, pos.z,
                SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 1.0F, 0.9F);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EntityEvent.DEATH) {
            ItemStack itemStack = this.getItem();
            ParticleOptions itemParticle = new ItemParticleOption(
                    ParticleTypes.ITEM,
                    itemStack.isEmpty() ? new ItemStack(ModItems.ENDER_SLIME_BALL) : itemStack
            );

            for (int i = 0; i < 16; ++i) {
                this.level().addParticle(
                        itemParticle,
                        this.getX(),
                        this.getY(),
                        this.getZ(),
                        (this.random.nextDouble() - 0.5D) * 0.35D,
                        this.random.nextDouble() * 0.25D,
                        (this.random.nextDouble() - 0.5D) * 0.35D
                );
            }

            for (int i = 0; i < 24; ++i) {
                this.level().addParticle(
                        ParticleTypes.PORTAL,
                        this.getX(),
                        this.getY() + this.random.nextDouble() * 1.5D,
                        this.getZ(),
                        this.random.nextGaussian() * 0.5D,
                        -this.random.nextDouble(),
                        this.random.nextGaussian() * 0.5D
                );
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putInt("BounceCount", this.bounceCount);
        if (this.lastSafePos != null) {
            compound.putDouble("SafeX", this.lastSafePos.x);
            compound.putDouble("SafeY", this.lastSafePos.y);
            compound.putDouble("SafeZ", this.lastSafePos.z);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.bounceCount = compound.getInt("BounceCount");
        if (compound.contains("SafeX") && compound.contains("SafeY") && compound.contains("SafeZ")) {
            this.lastSafePos = new Vec3(
                    compound.getDouble("SafeX"),
                    compound.getDouble("SafeY"),
                    compound.getDouble("SafeZ")
            );
        }
    }
}