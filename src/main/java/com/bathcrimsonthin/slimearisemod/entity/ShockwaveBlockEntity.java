package com.bathcrimsonthin.slimearisemod.entity;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public class ShockwaveBlockEntity extends Entity {

    private static final EntityDataAccessor<BlockState> DATA_BLOCK_STATE =
            SynchedEntityData.defineId(ShockwaveBlockEntity.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<Float> DATA_LIFT_HEIGHT =
            SynchedEntityData.defineId(ShockwaveBlockEntity.class, EntityDataSerializers.FLOAT);

    private int delayTicks = 0;
    private int ageTicks = 0;
    private float damage = 0.0F;
    private float knockbackStrength = 0.55F;
    private float upwardLift = 0.42F;
    private boolean dealtDamage = false;

    @Nullable
    private UUID ownerUuid;
    @Nullable
    private UUID allyPlayerUuid;
    @Nullable
    private LivingEntity cachedOwner;

    private static final int WAVE_DURATION = 10;

    public ShockwaveBlockEntity(EntityType<? extends ShockwaveBlockEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public ShockwaveBlockEntity(Level level, double x, double y, double z, BlockState state,
                                int delayTicks, float damage, float knockbackStrength, float upwardLift,
                                @Nullable LivingEntity owner) {
        this(ModEntities.SHOCKWAVE_BLOCK, level);
        this.setPos(x, y, z);
        this.entityData.set(DATA_BLOCK_STATE, state);
        this.delayTicks = delayTicks;
        this.damage = damage;
        this.knockbackStrength = knockbackStrength;
        this.upwardLift = upwardLift;
        if (owner != null) {
            this.ownerUuid = owner.getUUID();
            this.cachedOwner = owner;
            this.allyPlayerUuid = AlliedSlimeHelper.getOwnerUuid(owner);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_BLOCK_STATE, Blocks.DIRT.defaultBlockState());
        builder.define(DATA_LIFT_HEIGHT, 0.0F);
    }

    public BlockState getBlockState() {
        return this.entityData.get(DATA_BLOCK_STATE);
    }

    public float getLiftHeight() {
        return this.entityData.get(DATA_LIFT_HEIGHT);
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

        if (this.delayTicks > 0) {
            this.delayTicks--;
            return;
        }

        this.ageTicks++;
        if (this.ageTicks > WAVE_DURATION) {
            this.discard();
            return;
        }

        float progress = (float) this.ageTicks / (float) WAVE_DURATION;
        float lift = Mth.sin(progress * Mth.PI) * 0.42F;
        this.entityData.set(DATA_LIFT_HEIGHT, lift);

        // ブロックが実際に隆起するタイミング（ageTicks == 2〜4）で、この1ブロック上の接地対象のみにダメージ
        if (!this.dealtDamage && this.ageTicks >= 2 && this.ageTicks <= 4 && this.damage > 0.0F) {
            this.applyWaveHitAtThisBlock();
        }
    }

    private boolean isProtectedVictim(@Nullable LivingEntity owner, LivingEntity victim) {
        if (owner != null) {
            if (victim == owner || AlliedSlimeHelper.shouldProtectTarget(owner, victim)) {
                return true;
            }
            if (ModEntitySpawns.isSameSlimeStack(owner, victim)) {
                return true;
            }
        }
        // 発生源の地球スライムが消滅済みでも、召喚主プレイヤーや他の味方を誤爆から保護する
        if (this.allyPlayerUuid != null) {
            if (victim.getUUID().equals(this.allyPlayerUuid)) {
                return true;
            }
            if (victim instanceof OwnableEntity ownable && this.allyPlayerUuid.equals(ownable.getOwnerUUID())) {
                return true;
            }
            if (AlliedSlimeHelper.isAlliedTo(victim, this.allyPlayerUuid)) {
                return true;
            }
        }
        return false;
    }

    private void applyWaveHitAtThisBlock() {
        LivingEntity owner = this.getOwner();
        // この波ブロックの天面（getY() + 1.0）から高さ 0.35 ブロック以内の薄い判定ボックス
        double surfaceY = this.getY() + 1.0D;
        AABB hitBox = new AABB(
                this.getX() - 0.52D, surfaceY - 0.1D, this.getZ() - 0.52D,
                this.getX() + 0.52D, surfaceY + 0.35D, this.getZ() + 0.52D
        );

        List<LivingEntity> victims = this.level().getEntitiesOfClass(
                LivingEntity.class,
                hitBox,
                e -> e.isAlive()
                        && !(e instanceof EarthSlimeEntity)
                        && !this.isProtectedVictim(owner, e)
                        && e.onGround()
                        && e.getY() <= surfaceY + 0.25D
        );

        if (!victims.isEmpty()) {
            this.dealtDamage = true;
            for (LivingEntity victim : victims) {
                var source = (owner != null)
                        ? this.damageSources().mobAttack(owner)
                        : this.damageSources().generic();
                if (victim.hurt(source, this.damage)) {
                    Vec3 origin = (owner != null) ? owner.position() : this.position();
                    Vec3 diff = victim.position().subtract(origin);
                    Vec3 push = (diff.lengthSqr() > 1.0E-4D) ? diff.normalize() : Vec3.ZERO;
                    victim.setDeltaMovement(
                            push.x * this.knockbackStrength,
                            this.upwardLift,
                            push.z * this.knockbackStrength
                    );
                    victim.hurtMarked = true;
                }
            }
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        this.delayTicks = compound.getInt("Delay");
        this.ageTicks = compound.getInt("Age");
        this.damage = compound.getFloat("Damage");
        this.knockbackStrength = compound.getFloat("Knockback");
        this.upwardLift = compound.getFloat("UpwardLift");
        this.dealtDamage = compound.getBoolean("DealtDamage");
        if (compound.hasUUID("Owner")) {
            this.ownerUuid = compound.getUUID("Owner");
        }
        if (compound.hasUUID("AllyPlayer")) {
            this.allyPlayerUuid = compound.getUUID("AllyPlayer");
        }
        if (compound.contains("BlockState", 10)) {
            this.entityData.set(DATA_BLOCK_STATE, NbtUtils.readBlockState(this.level().holderLookup(Registries.BLOCK), compound.getCompound("BlockState")));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        compound.putInt("Delay", this.delayTicks);
        compound.putInt("Age", this.ageTicks);
        compound.putFloat("Damage", this.damage);
        compound.putFloat("Knockback", this.knockbackStrength);
        compound.putFloat("UpwardLift", this.upwardLift);
        compound.putBoolean("DealtDamage", this.dealtDamage);
        if (this.ownerUuid != null) {
            compound.putUUID("Owner", this.ownerUuid);
        }
        if (this.allyPlayerUuid != null) {
            compound.putUUID("AllyPlayer", this.allyPlayerUuid);
        }
        compound.put("BlockState", NbtUtils.writeBlockState(this.getBlockState()));
    }
}