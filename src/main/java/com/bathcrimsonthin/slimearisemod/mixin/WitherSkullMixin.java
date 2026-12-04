package com.bathcrimsonthin.slimearisemod.mixin;

import com.bathcrimsonthin.slimearisemod.entity.ProjectileInterceptHelper;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WitherSkull.class)
public abstract class WitherSkullMixin {

    @Inject(method = "onHit", at = @At("HEAD"), cancellable = true)
    private void slimearise$onWitherSkullHitHead(HitResult hitResult, CallbackInfo ci) {
        WitherSkull self = (WitherSkull) (Object) this;
        if (ProjectileInterceptHelper.tryInterceptHit(self, hitResult)) {
            ci.cancel();
        }
    }
}