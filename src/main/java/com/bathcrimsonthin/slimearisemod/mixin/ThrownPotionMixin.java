package com.bathcrimsonthin.slimearisemod.mixin;

import com.bathcrimsonthin.slimearisemod.entity.ProjectileInterceptHelper;
import com.bathcrimsonthin.slimearisemod.entity.SkyfallLinkManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ThrownPotion.class)
public abstract class ThrownPotionMixin {

    @Inject(method = "onHit", at = @At("HEAD"), cancellable = true)
    private void slimearise$onPotionHitHead(HitResult hitResult, CallbackInfo ci) {
        ThrownPotion self = (ThrownPotion) (Object) this;

        // 1. 敵が投げたポーションの吸収判定
        if (ProjectileInterceptHelper.tryInterceptHit(self, hitResult)) {
            ci.cancel();
            return;
        }

        // 2. 天球から降ってきたポーションがエンティティの頭頂部（上端）で早漏炸裂するのを防ぎ、
        //    胴体中央〜足元（または地面）まで到達してから炸裂させて効果を100%付与する
        if (!self.level().isClientSide
                && SkyfallLinkManager.isSkyfallProjectile(self)
                && hitResult instanceof EntityHitResult entityHit) {
            Entity target = entityHit.getEntity();
            double targetMidY = target.getY() + target.getBbHeight() * 0.45D;
            if (self.getY() > targetMidY) {
                // まだ頭付近にいる場合は通過させ、胴体中央〜地面まで落としてから炸裂させる
                ci.cancel();
            }
        }
    }
}