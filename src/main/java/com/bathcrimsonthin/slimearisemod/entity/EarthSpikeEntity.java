package com.bathcrimsonthin.slimearisemod.entity;

import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public class EarthSpikeEntity extends Entity {

    private static final EntityDataAccessor<Direction> DATA_DIRECTION =
            SynchedEntityData.defineId(EarthSpikeEntity.class, EntityDataSerializers.DIRECTION);
    private static final EntityDataAccessor<Float> DATA_EXTENSION =
            SynchedEntityData.defineId(EarthSpikeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<BlockState> DATA_SOURCE_BLOCK =
            SynchedEntityData.defineId(EarthSpikeEntity.class, EntityDataSerializers.BLOCK_STATE);

    private int warmupTicks = 0;
    private int lifeTicks = 22;
    private boolean dealtDamage = false;
    @Nullable
    private UUID ownerUuid;
    @Nullable
    private LivingEntity cachedOwner;

    public EarthSpikeEntity(EntityType<? extends EarthSpikeEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public EarthSpikeEntity(Level level, double x, double y, double z,
                            Direction spikeDirection, BlockState sourceBlockState,
                            int warmupTicks, @Nullable LivingEntity owner) {
        this(ModEntities.EARTH_SPIKE, level);
        this.setPos(x, y, z);
        this.entityData.set(DATA_DIRECTION, spikeDirection);
        this.entityData.set(DATA_SOURCE_BLOCK, sourceBlockState);
        this.warmupTicks = warmupTicks;
        if (owner != null) {
            this.ownerUuid = owner.getUUID();
            this.cachedOwner = owner;
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_DIRECTION, Direction.UP);
        builder.define(DATA_EXTENSION, 0.0F);
        builder.define(DATA_SOURCE_BLOCK, Blocks.STONE.defaultBlockState());
    }

    public Direction getSpikeDirection() {
        return this.entityData.get(DATA_DIRECTION);
    }

    public float getExtension() {
        return this.entityData.get(DATA_EXTENSION);
    }

    public BlockState getSourceBlockState() {
        return this.entityData.get(DATA_SOURCE_BLOCK);
    }

    @Nullable
    public LivingEntity getOwner() {
        if (this.cachedOwner != null && !this.cachedOwner.isRemoved()) {
            return this.cachedOwner;
        }
        if (this.ownerUuid != null && this.level() instanceof ServerLevel serverLevel) {
            Entity entity = serverLevel.getEntity(this.ownerUuid);
            if (entity instanceof LivingEntity living) {
                this.cachedOwner = living;
                return living;
            }
        }
        return null;
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) {
            return;
        }

        if (this.warmupTicks > 0) {
            this.warmupTicks--;
            if (this.level() instanceof ServerLevel serverLevel && this.warmupTicks % 2 == 0) {
                serverLevel.sendParticles(
                        new BlockParticleOption(ParticleTypes.BLOCK, this.getSourceBlockState()),
                        this.getX(), this.getY() + 0.15D, this.getZ(),
                        4, 0.2D, 0.2D, 0.2D, 0.05D
                );
            }
            return;
        }

        if (this.lifeTicks == 22) {
            this.playSound(this.getSourceBlockState().getSoundType().getBreakSound(), 1.0F, 0.75F);
        }

        float progress = 1.0F - Math.abs((this.lifeTicks - 11) / 11.0F);
        this.entityData.set(DATA_EXTENSION, Math.max(0.0F, progress));

        if (!this.dealtDamage && this.lifeTicks <= 16 && this.lifeTicks >= 10) {
            Direction dir = this.getSpikeDirection();
            Vec3 offset = Vec3.atLowerCornerOf(dir.getNormal()).scale(0.65D);
            AABB hitBox = this.getBoundingBox().inflate(0.45D).move(offset);

            LivingEntity owner = this.getOwner();
            List<LivingEntity> targets = this.level().getEntitiesOfClass(
                    LivingEntity.class,
                    hitBox,
                    e -> e != owner
                            && !(e instanceof EarthSlimeEntity)
                            && !AlliedSlimeHelper.shouldProtectTarget(owner, e)
                            && !ModEntitySpawns.isSameSlimeStack(owner, e)
                            && e.isAlive()
            );

            if (!targets.isEmpty()) {
                this.dealtDamage = true;
                for (LivingEntity target : targets) {
                    if (target.hurt(this.damageSources().mobProjectile(this, owner), 6.0F)) {
                        Vec3 knock = Vec3.atLowerCornerOf(dir.getNormal()).scale(0.45D);
                        target.push(knock.x, Math.max(0.28D, knock.y), knock.z);
                        target.hurtMarked = true;
                    }
                }
            }
        }

        if (--this.lifeTicks <= 0) {
            this.discard();
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        this.warmupTicks = compound.getInt("Warmup");
        this.lifeTicks = compound.getInt("Life");
        this.dealtDamage = compound.getBoolean("DealtDamage");
        if (compound.hasUUID("Owner")) {
            this.ownerUuid = compound.getUUID("Owner");
        }
        if (compound.contains("SourceBlock", 10)) {
            this.entityData.set(DATA_SOURCE_BLOCK,
                    NbtUtils.readBlockState(this.level().holderLookup(Registries.BLOCK), compound.getCompound("SourceBlock")));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        compound.putInt("Warmup", this.warmupTicks);
        compound.putInt("Life", this.lifeTicks);
        compound.putBoolean("DealtDamage", this.dealtDamage);
        if (this.ownerUuid != null) {
            compound.putUUID("Owner", this.ownerUuid);
        }
        compound.put("SourceBlock", NbtUtils.writeBlockState(this.getSourceBlockState()));
    }
}