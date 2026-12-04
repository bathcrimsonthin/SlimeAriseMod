package com.bathcrimsonthin.slimearisemod.mixin;

import com.bathcrimsonthin.slimearisemod.entity.ProjectileInterceptHelper;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractHurtingProjectile.class)
public abstract class AbstractHurtingProjectileMixin {

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void slimearise$onHurtingProjectileTickHead(CallbackInfo ci) {
        AbstractHurtingProjectile self = (AbstractHurtingProjectile) (Object) this;
        if (ProjectileInterceptHelper.tryPreInterceptTick(self)) {
            ci.cancel();
        }
    }
}