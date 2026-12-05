package com.bathcrimsonthin.slimearisemod.entity;

import com.bathcrimsonthin.slimearisemod.config.SlimeAriseConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.animal.Pufferfish;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class PufferfishSlimeEntity extends Slime {

    private boolean spawnedRider = false;

    public PufferfishSlimeEntity(EntityType<? extends Slime> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes();
    }

    /**
     * エンドクリスタルスライム単体の判定
     */
    public static boolean isEndCrystalSlime(Entity entity) {
        return entity != null && entity.getClass().getSimpleName().equals("EndCrystalSlimeEntity");
    }

    /**
     * フグスライムが EXCLUDE_EXPLOSIVE 時に除外する爆発系エンティティ（クリーパー・ボムスライム・エンドクリスタルスライム・エンドクリスタル）
     */
    public static boolean isExplosiveEntity(Entity entity) {
        return entity instanceof Creeper
                || entity instanceof BombSlimeEntity
                || entity instanceof EndCrystal
                || isEndCrystalSlime(entity);
    }

    // 搭乗中のフグ・上段のスライムに操縦権を渡さず、スライム自身のAIで移動・ジャンプさせる
    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return null;
    }

    // 上に別のスライムが積まれていても確実に内部のフグを取得する
    @Nullable
    public Pufferfish getPassengerPufferfish() {
        for (Entity passenger : this.getPassengers()) {
            if (passenger instanceof Pufferfish pufferfish) {
                return pufferfish;
            }
        }
        return null;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        SlimeAriseConfig.PufferfishSlimeAttackMode attackMode =
                SlimeAriseConfig.get().behavior.pufferfishSlimeAttackMode;
        if (attackMode == SlimeAriseConfig.PufferfishSlimeAttackMode.EXCLUDE_EXPLOSIVE && isExplosiveEntity(target)) {
            return false;
        }
        if (target instanceof Mob mob) {
            if (!this.canAttackMob(mob, attackMode, AlliedSlimeHelper.isAlliedSlime(this))) {
                return false;
            }
        }
        return super.canAttack(target);
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.level().isClientSide) {
            // 初回ティック時に内部へフグを搭乗させる
            if (!this.spawnedRider && this.isAlive()) {
                this.spawnedRider = true;
                Pufferfish pufferfish = EntityType.PUFFERFISH.create(this.level());
                if (pufferfish != null) {
                    pufferfish.moveTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
                    pufferfish.setPuffState(2);
                    pufferfish.setNoAi(true);
                    this.level().addFreshEntity(pufferfish);
                    pufferfish.startRiding(this, true);
                }
            }

            // 搭乗中のフグの窒息防止・最大膨張の維持・近接毒攻撃処理
            Pufferfish pufferfish = this.getPassengerPufferfish();
            if (pufferfish != null) {
                if (!pufferfish.isNoAi()) {
                    pufferfish.setNoAi(true);
                }
                pufferfish.setAirSupply(pufferfish.getMaxAirSupply());
                if (pufferfish.getPuffState() != 2) {
                    pufferfish.setPuffState(2);
                }
                this.applyPufferfishStingAround(pufferfish, 2);
            }
        }
    }

    private void applyPufferfishStingAround(Pufferfish pufferfish, int puffState) {
        double stingReach = 0.25D + 0.20D * this.getSize() + 0.10D * puffState;
        SlimeAriseConfig.PufferfishSlimeAttackMode attackMode =
                SlimeAriseConfig.get().behavior.pufferfishSlimeAttackMode;
        boolean isAllied = AlliedSlimeHelper.isAlliedSlime(this);

        List<LivingEntity> targets = this.level().getEntitiesOfClass(
                LivingEntity.class,
                this.getBoundingBox().inflate(stingReach),
                entity -> entity != this
                        && entity != pufferfish
                        && !(entity instanceof Pufferfish)
                        && !(entity instanceof PufferfishSlimeEntity)
                        && !(attackMode == SlimeAriseConfig.PufferfishSlimeAttackMode.EXCLUDE_EXPLOSIVE && isExplosiveEntity(entity))
                        && !(isAllied && isEndCrystalSlime(entity))
                        && !AlliedSlimeHelper.shouldProtectTarget(this, entity)
                        && !ModEntitySpawns.isSameSlimeStack(this, entity)
                        && entity.isAlive()
                        && this.hasLineOfSight(entity)
        );

        for (LivingEntity target : targets) {
            if (target instanceof Player player) {
                if (isAllied) {
                    continue;
                }
                if (!player.isCreative() && !player.isSpectator() && !player.isInvulnerable()) {
                    if (player.hurt(this.damageSources().mobAttack(pufferfish), (float) (1 + puffState))) {
                        if (player instanceof ServerPlayer serverPlayer && !pufferfish.isSilent()) {
                            serverPlayer.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.PUFFER_FISH_STING, 0.0F));
                        }
                        player.addEffect(new MobEffectInstance(MobEffects.POISON, 60 * puffState, 0), pufferfish);
                    }
                }
            } else if (target instanceof Mob mob && this.canAttackMob(mob, attackMode, isAllied)) {
                if (mob.hurt(this.damageSources().mobAttack(pufferfish), (float) (1 + puffState))) {
                    mob.addEffect(new MobEffectInstance(MobEffects.POISON, 60 * puffState, 0), pufferfish);
                    pufferfish.playSound(SoundEvents.PUFFER_FISH_STING, 1.0F, 1.0F);
                }
            }
        }
    }

    private boolean canAttackMob(Mob mob, SlimeAriseConfig.PufferfishSlimeAttackMode attackMode, boolean isAllied) {
        if (mob.getType().is(EntityTypeTags.AQUATIC)) {
            return false;
        }
        if (isAllied) {
            if (AlliedSlimeHelper.isAlliedSlime(mob) || !(mob instanceof Enemy) || isEndCrystalSlime(mob)) {
                return false;
            }
        }
        return switch (attackMode) {
            case INDISCRIMINATE -> true;
            case EXCLUDE_EXPLOSIVE -> !isExplosiveEntity(mob);
            case NO_MOBS -> false;
        };
    }

    @Override
    public void die(DamageSource damageSource) {
        if (!this.level().isClientSide && !this.isTiny()) {
            this.discardPassengerPufferfish();
        }
        super.die(damageSource);
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (!this.level().isClientSide && reason == Entity.RemovalReason.KILLED && !this.isTiny()) {
            this.discardPassengerPufferfish();
        }
        super.remove(reason);
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!this.level().isClientSide && passenger instanceof Pufferfish pufferfish && pufferfish.isAlive()) {
            pufferfish.setNoAi(false);
        }
    }

    private void discardPassengerPufferfish() {
        for (Entity passenger : List.copyOf(this.getPassengers())) {
            if (passenger instanceof Pufferfish) {
                passenger.discard();
            }
        }
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float partialTick) {
        if (passenger instanceof Pufferfish) {
            double yOffset = Math.max(0.05D, (dimensions.height() - passenger.getBbHeight()) * 0.5D);
            return new Vec3(0.0D, yOffset, 0.0D);
        }
        return super.getPassengerAttachmentPoint(passenger, dimensions, partialTick);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof Pufferfish) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        if (effect.getEffect().equals(MobEffects.POISON) && this.getPassengerPufferfish() != null) {
            return false;
        }
        return super.canBeAffected(effect);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putBoolean("SpawnedRider", this.spawnedRider);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.spawnedRider = compound.getBoolean("SpawnedRider");
    }
}