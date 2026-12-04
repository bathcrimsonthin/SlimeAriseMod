package com.bathcrimsonthin.slimearisemod.entity;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

public class SkyfallLinkManager {

    private static final String TAG_SKYFALL = "SlimeAriseSkyfall";
    private static final double SKYFALL_HEIGHT_OFFSET = 30.0D;

    private static final List<PendingSkyfall> PENDING = new ArrayList<>();
    private static final List<ActiveSkyfallProjectile> ACTIVE_PROJECTILES = new ArrayList<>();

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!PENDING.isEmpty()) {
                Iterator<PendingSkyfall> it = PENDING.iterator();
                while (it.hasNext()) {
                    PendingSkyfall task = it.next();
                    task.ticksLeft--;

                    if (task.ticksLeft <= 0) {
                        executeSkyfall(task);
                        it.remove();
                    }
                }
            }

            if (!ACTIVE_PROJECTILES.isEmpty()) {
                Iterator<ActiveSkyfallProjectile> hit = ACTIVE_PROJECTILES.iterator();
                while (hit.hasNext()) {
                    ActiveSkyfallProjectile active = hit.next();
                    if (!active.tick()) {
                        hit.remove();
                    }
                }
            }
        });
    }

    public static boolean isSkyfallProjectile(Entity entity) {
        return entity != null && entity.getTags().contains(TAG_SKYFALL);
    }

    public static void schedule(ServerLevel targetLevel, Vec3 fallbackGroundPos, @Nullable Entity dropTarget,
                                CompoundTag projectileNbt, double originalSpeed, int delayTicks) {
        schedule(targetLevel, fallbackGroundPos, dropTarget, null, projectileNbt, originalSpeed, delayTicks);
    }

    public static void schedule(ServerLevel targetLevel, Vec3 fallbackGroundPos, @Nullable Entity dropTarget,
                                @Nullable Entity newOwner, CompoundTag projectileNbt, double originalSpeed, int delayTicks) {
        int tunedDelay = Mth.clamp(delayTicks, 8, 14);
        UUID targetUuid = (dropTarget != null) ? dropTarget.getUUID() : null;
        UUID ownerUuid = (newOwner != null) ? newOwner.getUUID() : null;
        PENDING.add(new PendingSkyfall(targetLevel, fallbackGroundPos, targetUuid, ownerUuid, projectileNbt, originalSpeed, tunedDelay));
    }

    private static Vec3 resolveTargetGroundPos(PendingSkyfall task) {
        if (task.targetUuid != null) {
            Entity target = task.level.getEntity(task.targetUuid);
            if (target != null && target.isAlive()) {
                Vec3 vel = target.getDeltaMovement();
                Vec3 predicted = target.position().add(vel.x * 4.5D, 0.0D, vel.z * 4.5D);
                task.lastKnownGroundPos = predicted;
                return predicted;
            }
        }
        return task.lastKnownGroundPos;
    }

    private static void executeSkyfall(PendingSkyfall task) {
        Vec3 groundPos = resolveTargetGroundPos(task);
        Entity targetEntity = (task.targetUuid != null) ? task.level.getEntity(task.targetUuid) : null;

        int surfaceY = task.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(groundPos.x), Mth.floor(groundPos.z));
        double baseGroundY = (targetEntity != null && targetEntity.isAlive())
                ? Math.max(targetEntity.getY(), surfaceY)
                : Math.max(groundPos.y, surfaceY);

        double spawnX = groundPos.x;
        double spawnY = baseGroundY + SKYFALL_HEIGHT_OFFSET;
        double spawnZ = groundPos.z;

        task.level.sendParticles(ParticleTypes.END_ROD, spawnX, spawnY, spawnZ, 12, 0.35D, 0.2D, 0.35D, 0.03D);

        CompoundTag cleanNbt = task.projectileNbt.copy();
        cleanNbt.remove("inGround");
        cleanNbt.remove("life");
        cleanNbt.remove("LeftOwner");
        cleanNbt.remove("HasBeenShot");
        if (task.newOwnerUuid != null) {
            cleanNbt.remove("Owner");
        }

        Entity recreated = EntityType.loadEntityRecursive(cleanNbt, task.level, entity -> {
            entity.moveTo(spawnX, spawnY, spawnZ, 0.0F, 90.0F);
            return entity;
        });

        if (recreated instanceof Projectile projectile) {
            projectile.addTag(TAG_SKYFALL);

            // 防御者（プレイヤー等）を新しい持ち主(Owner)に設定する
            // これによりガストの火の玉反射即死判定や討伐クレジットが正常に機能する
            if (task.newOwnerUuid != null) {
                Entity newOwner = findEntityAcrossLevels(task.level, task.newOwnerUuid);
                if (newOwner != null) {
                    projectile.setOwner(newOwner);
                }
            }

            boolean isPotion = projectile instanceof ThrownPotion;
            double fallSpeed = isPotion
                    ? 1.95D
                    : Math.max(task.originalSpeed * 1.45D, 3.2D);

            Vec3 aimDir = new Vec3(0.0D, -1.0D, 0.0D);
            if (targetEntity != null && targetEntity.isAlive()) {
                double aimHeightRatio = isPotion ? 0.25D : 0.50D;
                Vec3 targetPoint = targetEntity.position().add(0.0D, targetEntity.getBbHeight() * aimHeightRatio, 0.0D);
                Vec3 delta = targetPoint.subtract(spawnX, spawnY, spawnZ);
                if (delta.lengthSqr() > 1.0E-4D) {
                    aimDir = delta.normalize();
                }
            }

            projectile.setDeltaMovement(aimDir.scale(fallSpeed));
            projectile.hasImpulse = true;

            if (projectile instanceof AbstractArrow arrow) {
                arrow.setCritArrow(true);
                arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            }

            task.level.addFreshEntity(projectile);
            task.level.playSound(null, spawnX, spawnY, spawnZ,
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 1.65F);

            UUID livingTargetUuid = (targetEntity instanceof LivingEntity living && living.isAlive())
                    ? living.getUUID()
                    : null;
            ACTIVE_PROJECTILES.add(new ActiveSkyfallProjectile(task.level, projectile.getUUID(), livingTargetUuid, fallSpeed, isPotion));
        }
    }

    @Nullable
    private static Entity findEntityAcrossLevels(ServerLevel primaryLevel, UUID uuid) {
        Entity found = primaryLevel.getEntity(uuid);
        if (found != null) {
            return found;
        }
        for (ServerLevel level : primaryLevel.getServer().getAllLevels()) {
            if (level != primaryLevel) {
                found = level.getEntity(uuid);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static class PendingSkyfall {
        final ServerLevel level;
        Vec3 lastKnownGroundPos;
        @Nullable
        final UUID targetUuid;
        @Nullable
        final UUID newOwnerUuid;
        final CompoundTag projectileNbt;
        final double originalSpeed;
        int ticksLeft;

        PendingSkyfall(ServerLevel level, Vec3 groundPos, @Nullable UUID targetUuid, @Nullable UUID newOwnerUuid,
                       CompoundTag projectileNbt, double originalSpeed, int ticksLeft) {
            this.level = level;
            this.lastKnownGroundPos = groundPos;
            this.targetUuid = targetUuid;
            this.newOwnerUuid = newOwnerUuid;
            this.projectileNbt = projectileNbt;
            this.originalSpeed = originalSpeed;
            this.ticksLeft = ticksLeft;
        }
    }

    private static class ActiveSkyfallProjectile {
        final ServerLevel level;
        final UUID projectileUuid;
        @Nullable
        final UUID targetUuid;
        final double speed;
        final boolean isPotion;
        int remainingTicks = 40;

        ActiveSkyfallProjectile(ServerLevel level, UUID projectileUuid, @Nullable UUID targetUuid, double speed, boolean isPotion) {
            this.level = level;
            this.projectileUuid = projectileUuid;
            this.targetUuid = targetUuid;
            this.speed = speed;
            this.isPotion = isPotion;
        }

        boolean tick() {
            if (--remainingTicks <= 0) {
                return false;
            }

            Entity projEntity = level.getEntity(projectileUuid);
            if (!(projEntity instanceof Projectile proj) || !proj.isAlive() || proj.onGround()) {
                return false;
            }

            Vec3 currentVel = proj.getDeltaMovement();
            if (currentVel.lengthSqr() < 0.25D) {
                return false;
            }
            if (proj instanceof AbstractArrow) {
                CompoundTag checkTag = new CompoundTag();
                proj.saveWithoutId(checkTag);
                if (checkTag.getBoolean("inGround")) {
                    return false;
                }
            }

            level.sendParticles(
                    ParticleTypes.END_ROD,
                    proj.getX(), proj.getY(), proj.getZ(),
                    2, 0.03D, 0.03D, 0.03D, 0.0D
            );
            level.sendParticles(
                    ParticleTypes.GLOW,
                    proj.getX(), proj.getY(), proj.getZ(),
                    1, 0.04D, 0.04D, 0.04D, 0.0D
            );

            if (targetUuid != null) {
                Entity targetEntity = level.getEntity(targetUuid);
                if (targetEntity != null && targetEntity.isAlive() && proj.getY() > targetEntity.getY() + 0.35D) {
                    double aimRatio = isPotion ? 0.25D : 0.50D;
                    Vec3 targetCenter = targetEntity.position().add(0.0D, targetEntity.getBbHeight() * aimRatio, 0.0D);
                    Vec3 desiredDir = targetCenter.subtract(proj.position()).normalize();
                    Vec3 currentDir = currentVel.normalize();

                    Vec3 blendedDir = currentDir.lerp(desiredDir, 0.30D).normalize();
                    proj.setDeltaMovement(blendedDir.scale(speed));
                    proj.hasImpulse = true;
                }
            }

            return true;
        }
    }
}