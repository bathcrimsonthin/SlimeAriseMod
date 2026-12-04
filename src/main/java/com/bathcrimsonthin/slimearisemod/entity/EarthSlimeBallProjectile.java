package com.bathcrimsonthin.slimearisemod.entity;

import com.bathcrimsonthin.slimearisemod.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.jetbrains.annotations.Nullable;

public class EarthSlimeBallProjectile extends ThrowableItemProjectile {

    public EarthSlimeBallProjectile(EntityType<? extends ThrowableItemProjectile> type, Level level) {
        super(type, level);
    }

    public EarthSlimeBallProjectile(Level level, LivingEntity shooter) {
        super(ModEntities.EARTH_SLIME_BALL_PROJECTILE, shooter, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.EARTH_SLIME_BALL;
    }

    @Override
    public boolean fireImmune() {
        // 溶岩に触れてもオーブ生成前に燃え尽きないようにする
        return true;
    }

    @Nullable
    private LivingEntity getLivingOwner() {
        return this.getOwner() instanceof LivingEntity living ? living : null;
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            BlockPos pos = this.blockPosition();
            FluidState fluid = serverLevel.getFluidState(pos);
            if (fluid.isEmpty()) {
                pos = BlockPos.containing(this.getX(), this.getY() - 0.15D, this.getZ());
                fluid = serverLevel.getFluidState(pos);
            }

            if (fluid.is(FluidTags.LAVA) || fluid.is(FluidTags.WATER)) {
                EarthSlimeAbilityHelper.spawnManualLiquidOrb(serverLevel, pos, fluid.is(FluidTags.LAVA), this.getLivingOwner());
                this.spawnBreakParticles(serverLevel);
                this.discard();
            }
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            EarthSlimeAbilityHelper.triggerAtTarget(
                    serverLevel,
                    result.getBlockPos(),
                    result.getDirection(),
                    this.getLivingOwner()
            );
            this.spawnBreakParticles(serverLevel);
            this.discard();
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        result.getEntity().hurt(this.damageSources().thrown(this, this.getOwner()), 1.0F);
        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            BlockPos belowPos = result.getEntity().blockPosition().below();
            EarthSlimeAbilityHelper.triggerAtTarget(serverLevel, belowPos, Direction.UP, this.getLivingOwner());
            this.spawnBreakParticles(serverLevel);
            this.discard();
        }
    }

    private void spawnBreakParticles(ServerLevel level) {
        this.playSound(SoundEvents.SLIME_SQUISH, 0.9F, 1.1F);
        ParticleOptions particle = new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(this.getDefaultItem()));
        level.sendParticles(particle, this.getX(), this.getY(), this.getZ(), 10, 0.15D, 0.15D, 0.15D, 0.05D);
    }
}