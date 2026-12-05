package com.bathcrimsonthin.slimearisemod.entity;

import com.bathcrimsonthin.slimearisemod.item.ModItems;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

public class ThrownCloudSlimeBallEntity extends ThrowableItemProjectile {

    public ThrownCloudSlimeBallEntity(EntityType<? extends ThrowableItemProjectile> type, Level level) {
        super(type, level);
    }

    public ThrownCloudSlimeBallEntity(Level level, LivingEntity shooter) {
        super(ModEntities.THROWN_CLOUD_SLIME_BALL, shooter, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.CLOUD_SLIME_BALL;
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        Entity hitEntity = result.getEntity();
        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel
                && hitEntity instanceof LivingEntity livingTarget) {
            // 対象の頭上に追尾する小さなスライム雨雲を発生させる（160 tick = 8秒）
            MiniSlimeRainCloudEntity miniCloud = new MiniSlimeRainCloudEntity(serverLevel, livingTarget, 160);
            serverLevel.addFreshEntity(miniCloud);
            serverLevel.playSound(null, livingTarget.getX(), livingTarget.getY(), livingTarget.getZ(),
                    SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 0.8F, 1.4F);
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, this.getItem()),
                    this.getX(), this.getY(), this.getZ(),
                    8, 0.15D, 0.15D, 0.15D, 0.05D);
            this.discard();
        }
    }
}