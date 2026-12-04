package com.bathcrimsonthin.slimearisemod.entity;

import com.bathcrimsonthin.slimearisemod.item.PseudoCelestialSphereItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.entity.projectile.windcharge.AbstractWindCharge;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class ProjectileInterceptHelper {

    private ProjectileInterceptHelper() {
    }

    /**
     * 移動ステップの直前に進路上のシールド／地球スライムを先読みして吸収する
     */
    public static boolean tryPreInterceptTick(Projectile self) {
        if (self.level().isClientSide || !self.isAlive() || SkyfallLinkManager.isSkyfallProjectile(self)) {
            return false;
        }

        Vec3 vel = self.getDeltaMovement();
        // ポーション・火の玉などは少し広めに先読みして、足元着弾より前に捕捉する
        double inflate = (self instanceof ThrownPotion || self instanceof AbstractHurtingProjectile) ? 0.65D : 0.35D;
        AABB sweepBox = self.getBoundingBox().expandTowards(vel).inflate(inflate);
        List<LivingEntity> nearby = self.level().getEntitiesOfClass(LivingEntity.class, sweepBox,
                e -> e.isAlive() && e != self.getOwner());

        for (LivingEntity target : nearby) {
            if (tryAbsorbByEntity(self, target)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 着弾・弾き返し（hitTargetOrDeflectSelf / onHit）の直前に割り込んで吸収する
     */
    public static boolean tryInterceptHit(Projectile self, HitResult hitResult) {
        if (self.level().isClientSide || !self.isAlive() || SkyfallLinkManager.isSkyfallProjectile(self)) {
            return false;
        }

        // 1. エンティティ直撃時
        if (hitResult instanceof EntityHitResult entityHit) {
            if (tryAbsorbByEntity(self, entityHit.getEntity())) {
                return true;
            }
        }

        // 2. スプラッシュポーションはウィッチが足元（地面）狙いで投げるため、
        //    効果半径(4.0)より手前の 3.6 ブロック以内で構えていれば確実に吸い込む
        if (self instanceof ThrownPotion) {
            Vec3 hitPos = hitResult.getLocation();
            AABB potionBox = new AABB(hitPos, hitPos).inflate(3.6D);
            List<LivingEntity> nearby = self.level().getEntitiesOfClass(LivingEntity.class, potionBox,
                    e -> e.isAlive() && e != self.getOwner());
            for (LivingEntity target : nearby) {
                if (tryAbsorbByEntity(self, target)) {
                    return true;
                }
            }
        }

        // 3. その他の爆発・範囲投擲物（ウィザースカル・火の玉・ウィンドチャージ・シュルカー弾等）
        if (self instanceof AbstractHurtingProjectile
                || self instanceof AbstractWindCharge
                || self instanceof ShulkerBullet) {
            Vec3 hitPos = hitResult.getLocation();
            AABB splashBox = new AABB(hitPos, hitPos).inflate(2.5D);
            List<LivingEntity> nearby = self.level().getEntitiesOfClass(LivingEntity.class, splashBox,
                    e -> e.isAlive() && e != self.getOwner());
            for (LivingEntity target : nearby) {
                if (tryAbsorbByEntity(self, target)) {
                    return true;
                }
            }
        }

        return false;
    }

    private static boolean tryAbsorbByEntity(Projectile self, Entity hitEntity) {
        if (hitEntity instanceof EarthSlimeEntity earthSlime) {
            return earthSlime.tryAbsorbProjectile(self, self.getOwner());
        }
        if (hitEntity instanceof LivingEntity living) {
            return PseudoCelestialSphereItem.tryAbsorbProjectile(living, self, self.getOwner());
        }
        return false;
    }
}