package com.bathcrimsonthin.slimearisemod.item;

import com.bathcrimsonthin.slimearisemod.config.SlimeAriseConfig;
import com.bathcrimsonthin.slimearisemod.entity.SkyfallLinkManager;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class PseudoCelestialSphereItem extends ShieldItem {

    public PseudoCelestialSphereItem(Properties properties) {
        super(properties.durability(672));
    }

    public static void registerEvents() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(PseudoCelestialSphereItem::onAllowDamage);
    }

    private static boolean onAllowDamage(LivingEntity defender, DamageSource source, float amount) {
        Entity direct = source.getDirectEntity();
        if (direct instanceof Projectile projectile) {
            if (tryAbsorbProjectile(defender, projectile, source.getEntity())) {
                return false;
            }
        }
        return true;
    }

    public static boolean tryAbsorbProjectile(LivingEntity defender, Projectile projectile, @Nullable Entity attacker) {
        if (defender.level().isClientSide || !(defender.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        if (!SlimeAriseConfig.get().behavior.allowEarthSlimeSkyfallLink) {
            return false;
        }
        if (!projectile.isAlive() || SkyfallLinkManager.isSkyfallProjectile(projectile)) {
            return false;
        }

        if (!defender.isUsingItem()) {
            return false;
        }
        ItemStack activeShield = defender.getUseItem();
        if (!(activeShield.getItem() instanceof PseudoCelestialSphereItem)) {
            return false;
        }

        Vec3 look = defender.getLookAngle();
        Vec3 horizLook = new Vec3(look.x, 0.0D, look.z);
        Vec3 toProjectile = projectile.position().subtract(defender.position());
        Vec3 horizToProj = new Vec3(toProjectile.x, 0.0D, toProjectile.z);
        if (horizLook.lengthSqr() > 1.0E-5D && horizToProj.lengthSqr() > 2.56D) {
            if (horizLook.normalize().dot(horizToProj.normalize()) < -0.20D) {
                return false;
            }
        }

        Entity owner = (attacker != null) ? attacker : projectile.getOwner();
        absorbAndScheduleSkyfall(serverLevel, defender, projectile, owner);

        serverLevel.playSound(null, defender.getX(), defender.getY(), defender.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.45F);
        serverLevel.playSound(null, defender.getX(), defender.getY(), defender.getZ(),
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.85F, 1.15F);

        double fx = defender.getX() + look.x * 0.65D;
        double fy = defender.getY(0.65D);
        double fz = defender.getZ() + look.z * 0.65D;

        serverLevel.sendParticles(ParticleTypes.END_ROD, fx, fy, fz, 14, 0.22D, 0.22D, 0.22D, 0.05D);
        serverLevel.sendParticles(ParticleTypes.GLOW, fx, fy, fz, 10, 0.22D, 0.22D, 0.22D, 0.04D);

        EquipmentSlot slot = (defender.getUsedItemHand() == InteractionHand.MAIN_HAND)
                ? EquipmentSlot.MAINHAND
                : EquipmentSlot.OFFHAND;
        activeShield.hurtAndBreak(1, defender, slot);

        projectile.discard();
        return true;
    }

    private static void absorbAndScheduleSkyfall(ServerLevel currentLevel, LivingEntity defender,
                                                 Projectile projectile, @Nullable Entity attacker) {
        CompoundTag savedNbt = new CompoundTag();
        if (!projectile.saveAsPassenger(savedNbt)) {
            return;
        }
        savedNbt.remove("inGround");
        savedNbt.remove("life");
        savedNbt.remove("LeftOwner");
        savedNbt.remove("HasBeenShot");

        double originalSpeed = projectile.getDeltaMovement().length();
        ServerLevel overworld = currentLevel.getServer().overworld();
        boolean isOverworld = currentLevel.dimension() == Level.OVERWORLD;

        ServerLevel targetLevel;
        Entity dropTarget = null;
        Vec3 targetGroundPos;

        Vec3 fallbackForward = defender.position().add(defender.getLookAngle().multiply(8.0D, 0.0D, 8.0D));

        if (isOverworld) {
            targetLevel = currentLevel;
            if (attacker != null && attacker.isAlive() && attacker != defender && attacker.level() == currentLevel) {
                dropTarget = attacker;
                targetGroundPos = attacker.position();
            } else {
                targetGroundPos = fallbackForward;
            }
        } else {
            targetLevel = overworld;
            if (attacker != null && attacker.isAlive() && attacker != defender && attacker.level() == overworld) {
                dropTarget = attacker;
                targetGroundPos = attacker.position();
            } else {
                double scale = DimensionType.getTeleportationScale(currentLevel.dimensionType(), overworld.dimensionType());
                targetGroundPos = new Vec3(fallbackForward.x * scale, fallbackForward.y, fallbackForward.z * scale);
            }
        }

        int delayTicks = SlimeAriseConfig.get().behavior.earthSlimeSkyfallDelayTicks;
        // 防御者(defender)を新しいOwnerとして渡すことで、ガストへの火の玉一撃撃破やプレイヤー討伐判定を有効化
        SkyfallLinkManager.schedule(targetLevel, targetGroundPos, dropTarget, defender, savedNbt, originalSpeed, delayTicks);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repairCandidate) {
        return repairCandidate.is(ModItems.EARTH_SLIME_BALL) || super.isValidRepairItem(stack, repairCandidate);
    }
}