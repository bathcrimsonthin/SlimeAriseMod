package com.bathcrimsonthin.slimearisemod.mixin;

import com.bathcrimsonthin.slimearisemod.advancement.ModCriteria;
import com.bathcrimsonthin.slimearisemod.effect.ModEffects;
import com.bathcrimsonthin.slimearisemod.entity.FarmlandSlimeEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(FarmBlock.class)
public abstract class FarmBlockTrampleMixin {

    @Inject(method = "fallOn", at = @At("HEAD"), cancellable = true)
    private void slimearisemod$preventTrampleWhenProtected(Level level, BlockState state, BlockPos pos,
                                                           Entity entity, float fallDistance, CallbackInfo ci) {
        if (entity instanceof FarmlandSlimeEntity) {
            entity.causeFallDamage(fallDistance, 1.0F, entity.damageSources().fall());
            ci.cancel();
            return;
        }

        boolean hasSoilProtection = entity instanceof LivingEntity living
                && living.hasEffect(ModEffects.SOIL_PROTECTION);

        List<FarmlandSlimeEntity> nearbySlimes = level.getEntitiesOfClass(
                FarmlandSlimeEntity.class,
                new AABB(pos).inflate(6.0D),
                FarmlandSlimeEntity::isAlive
        );

        if (hasSoilProtection || !nearbySlimes.isEmpty()) {
            // バニラの fallOn と同じく落下ダメージだけは処理し、turnToDirt（踏み荒らし）だけをキャンセルする
            entity.causeFallDamage(fallDistance, 1.0F, entity.damageSources().fall());
            ci.cancel();

            if (!level.isClientSide && level instanceof ServerLevel serverLevel && fallDistance > 0.5F) {
                serverLevel.sendParticles(
                        ParticleTypes.COMPOSTER,
                        pos.getX() + 0.5D, pos.getY() + 1.05D, pos.getZ() + 0.5D,
                        6, 0.3D, 0.1D, 0.3D, 0.0D
                );
                serverLevel.playSound(null, pos, SoundEvents.HOE_TILL, SoundSource.BLOCKS, 0.45F, 1.4F);

                if (entity instanceof ServerPlayer serverPlayer) {
                    ModCriteria.FARMLAND_PROTECTED_BY_SLIME.trigger(serverPlayer);
                } else {
                    for (ServerPlayer nearbyPlayer : serverLevel.getEntitiesOfClass(
                            ServerPlayer.class, new AABB(pos).inflate(10.0D))) {
                        ModCriteria.FARMLAND_PROTECTED_BY_SLIME.trigger(nearbyPlayer);
                    }
                }
            }
        }
    }
}