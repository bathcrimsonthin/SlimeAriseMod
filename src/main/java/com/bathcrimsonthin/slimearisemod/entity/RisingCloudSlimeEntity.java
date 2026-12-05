package com.bathcrimsonthin.slimearisemod.entity;

import com.bathcrimsonthin.slimearisemod.block.CloudSlimeBlock;
import com.bathcrimsonthin.slimearisemod.block.ModBlocks;
import com.bathcrimsonthin.slimearisemod.particle.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 雲スライムブロックが上空へゆっくり浮上する際の逆落下エンティティ。
 */
public class RisingCloudSlimeEntity extends Entity {

    private static final EntityDataAccessor<BlockPos> DATA_START_POS =
            SynchedEntityData.defineId(RisingCloudSlimeEntity.class, EntityDataSerializers.BLOCK_POS);

    /** バニラの砂利（FallingBlockEntity）と同じ空中滞在限界時間（600 tick = 30秒） */
    private static final int MAX_RISE_TICKS = 600;
    /** ゆっくり上昇する一定速度（ブロック/tick） */
    private static final double RISE_SPEED = 0.075D;

    private BlockState blockState = ModBlocks.CLOUD_SLIME_BLOCK.defaultBlockState();
    private int riseTime = 0;

    public RisingCloudSlimeEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    @Nullable
    public static RisingCloudSlimeEntity riseFromBlock(ServerLevel level, BlockPos pos, BlockState state) {
        RisingCloudSlimeEntity entity = new RisingCloudSlimeEntity(ModEntities.RISING_CLOUD_SLIME, level);
        entity.blockState = state.hasProperty(CloudSlimeBlock.POWERED)
                ? state.setValue(CloudSlimeBlock.POWERED, false)
                : state;
        entity.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        entity.setDeltaMovement(0.0D, RISE_SPEED, 0.0D);
        entity.xo = pos.getX() + 0.5D;
        entity.yo = pos.getY();
        entity.zo = pos.getZ() + 0.5D;
        entity.setStartPos(pos);

        level.setBlock(pos, state.getFluidState().createLegacyBlock(), 3);
        level.addFreshEntity(entity);
        return entity;
    }

    public void setStartPos(BlockPos pos) {
        this.entityData.set(DATA_START_POS, pos);
    }

    public BlockPos getStartPos() {
        return this.entityData.get(DATA_START_POS);
    }

    public BlockState getBlockState() {
        return this.blockState;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_START_POS, BlockPos.ZERO);
    }

    @Override
    public boolean canBeCollidedWith() {
        return this.isAlive();
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean isSilent() {
        return true;
    }

    @Override
    public void tick() {
        if (this.blockState.isAir()) {
            this.discard();
            return;
        }

        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();

        this.riseTime++;
        AABB prevBox = this.getBoundingBox();

        // 一定速度で上昇
        this.setDeltaMovement(0.0D, RISE_SPEED, 0.0D);
        this.move(MoverType.SELF, this.getDeltaMovement());

        AABB newBox = this.getBoundingBox();
        double newTopY = newBox.maxY;

        AABB supportBox = new AABB(
                newBox.minX - 0.02D, prevBox.maxY - 0.45D, newBox.minZ - 0.02D,
                newBox.maxX + 0.02D, newTopY + 0.25D, newBox.maxZ + 0.02D
        );

        List<Entity> riders = this.level().getEntities(this, supportBox,
                e -> e != this && !e.noPhysics);

        for (Entity rider : riders) {
            Vec3 rVel = rider.getDeltaMovement();

            boolean hasAuthority = (rider instanceof Player)
                    ? this.level().isClientSide
                    : !this.level().isClientSide;

            if (!hasAuthority) {
                rider.resetFallDistance();
                continue;
            }

            // 1. 落下してきた場合（バウンド・スニーク着地）
            if (rVel.y < -0.25D && rider.getY() >= prevBox.maxY - 0.45D) {
                rider.resetFallDistance();

                if (!rider.isSuppressingBounce()) {
                    double bounceFactor = (rider instanceof LivingEntity) ? 1.0D : 0.8D;
                    double bounceVy = Math.max(-rVel.y * bounceFactor, RISE_SPEED + 0.36D);

                    rider.setPos(rider.getX(), newTopY + 0.03D, rider.getZ());
                    rider.setDeltaMovement(rVel.x, bounceVy, rVel.z);
                    rider.setOnGround(false);
                } else {
                    rider.setPos(rider.getX(), newTopY, rider.getZ());
                    rider.setDeltaMovement(rVel.x, 0.0D, rVel.z);
                    rider.setOnGround(true);
                }
                continue;
            }

            // 2. 通常乗っている場合
            if (rider.getY() >= prevBox.maxY - 0.15D
                    && rider.getY() < newTopY + 0.08D
                    && rVel.y >= -0.25D
                    && rVel.y <= RISE_SPEED + 0.02D) {
                rider.resetFallDistance();
                rider.setPos(rider.getX(), newTopY, rider.getZ());
                double friction = rider.isSuppressingBounce() ? 0.55D : 0.84D;
                rider.setDeltaMovement(rVel.x * friction, 0.0D, rVel.z * friction);
                rider.setOnGround(true);
            }
        }

        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            BlockPos currentPos = this.blockPosition();

            // 1. 砂利と同じ 600 tick（30秒）以上空中に留まった場合は無音でアイテム化する
            if (this.riseTime >= MAX_RISE_TICKS) {
                serverLevel.sendParticles(ModParticles.SLIME_RAIN,
                        this.getX(), this.getY() + 0.5D, this.getZ(),
                        4, 0.35D, 0.35D, 0.35D, 0.0D);
                Block.popResource(serverLevel, currentPos, this.blockState.getBlock().asItem().getDefaultInstance());
                this.discard();
                return;
            }

            // 2. 天井（上のブロック）にぶつかったらブロックとして定着する
            boolean hitCeiling = this.verticalCollision && this.getDeltaMovement().y >= 0.0D;
            boolean blockedAbove = !CloudSlimeBlock.canRiseThrough(serverLevel, currentPos.above());

            if (hitCeiling || blockedAbove) {
                BlockState targetState = serverLevel.getBlockState(currentPos);
                if (targetState.canBeReplaced()) {
                    boolean powered = serverLevel.hasNeighborSignal(currentPos);
                    BlockState placedState = this.blockState.hasProperty(CloudSlimeBlock.POWERED)
                            ? this.blockState.setValue(CloudSlimeBlock.POWERED, powered)
                            : this.blockState;
                    serverLevel.setBlock(currentPos, placedState, 3);
                    serverLevel.scheduleTick(currentPos, placedState.getBlock(), 2);
                } else {
                    Block.popResource(serverLevel, currentPos, this.blockState.getBlock().asItem().getDefaultInstance());
                }
                this.discard();
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        compound.putInt("RiseTime", this.riseTime);
        compound.putBoolean("Powered", this.blockState.hasProperty(CloudSlimeBlock.POWERED)
                && this.blockState.getValue(CloudSlimeBlock.POWERED));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        this.riseTime = compound.getInt("RiseTime");
        boolean powered = compound.getBoolean("Powered");
        this.blockState = ModBlocks.CLOUD_SLIME_BLOCK.defaultBlockState()
                .setValue(CloudSlimeBlock.POWERED, powered);
    }
}