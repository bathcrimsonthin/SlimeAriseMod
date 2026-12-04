package com.bathcrimsonthin.slimearisemod.mixin;

import com.bathcrimsonthin.slimearisemod.entity.ProjectileInterceptHelper;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Projectile.class)
public abstract class ProjectileImpactMixin {

    @Inject(method = "hitTargetOrDeflectSelf", at = @At("HEAD"), cancellable = true)
    private void slimearise$onHitOrDeflectHead(HitResult hitResult, CallbackInfoReturnable<ProjectileDeflection> cir) {
        Projectile self = (Projectile) (Object) this;
        if (ProjectileInterceptHelper.tryInterceptHit(self, hitResult)) {
            cir.setReturnValue(ProjectileDeflection.NONE);
        }
    }

    @Inject(method = "onHit", at = @At("HEAD"), cancellable = true)
    private void slimearise$onHitHead(HitResult hitResult, CallbackInfo ci) {
        Projectile self = (Projectile) (Object) this;
        if (ProjectileInterceptHelper.tryInterceptHit(self, hitResult)) {
            ci.cancel();
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void slimearise$onProjectileTickHead(CallbackInfo ci) {
        Projectile self = (Projectile) (Object) this;
        if (ProjectileInterceptHelper.tryPreInterceptTick(self)) {
            ci.cancel();
        }
    }
}