package com.bathcrimsonthin.slimearisemod.entity;

import com.bathcrimsonthin.slimearisemod.effect.LunacyEffect;
import com.bathcrimsonthin.slimearisemod.effect.ModEffects;
import com.bathcrimsonthin.slimearisemod.item.ModItems;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class MoonSlimeEntity extends Slime {

    private int beamCooldownTicks = 10; // 接敵後 0.5秒 で初回ビーム
    private int pullCooldownTicks = 20; // 接敵後 1.0秒 で初回引き寄せ

    public MoonSlimeEntity(EntityType<? extends Slime> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.FOLLOW_RANGE, 28.0D);
    }

    /**
     * 月齢に応じた強さ係数を返す
     * 新月(4) = 0.0F（普通のスライムと同等）
     * 三日月/下弦(3,5) = 0.25F
     * 半月(2,6) = 0.5F
     * 十三夜/十六夜(1,7) = 0.75F
     * 満月(0) = 1.0F（フルパワー）
     */
    public float getMoonStrength() {
        int phase = this.level().getMoonPhase();
        int distFromNewMoon = Math.abs(phase - 4);
        return Mth.clamp(distFromNewMoon / 4.0F, 0.0F, 1.0F);
    }

    public boolean isNewMoon() {
        return this.level().getMoonPhase() == 4;
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            float strength = this.getMoonStrength();
            if (strength <= 0.0F || this.isTiny()) {
                // 新月のとき・最小サイズは普通のスライムと完全に同じ挙動
                return;
            }

            // 低重力（落下速度を緩和）
            Vec3 vel = this.getDeltaMovement();
            if (!this.onGround() && vel.y < -0.15D) {
                double maxFall = -0.35D + strength * 0.18D;
                if (vel.y < maxFall) {
                    this.setDeltaMovement(vel.x, maxFall, vel.z);
                }
            }

            LivingEntity target = this.getTarget();
            if (target == null || !target.isAlive() || AlliedSlimeHelper.shouldProtectTarget(this, target)) {
                // ターゲットがいない間は初動クールダウンを短く維持し、接敵直後に即発動させる
                if (this.beamCooldownTicks > 10) {
                    this.beamCooldownTicks = 10;
                }
                if (this.pullCooldownTicks > 20) {
                    this.pullCooldownTicks = 20;
                }
                return;
            }

            if (this.beamCooldownTicks > 0) {
                this.beamCooldownTicks--;
            }
            if (this.pullCooldownTicks > 0) {
                this.pullCooldownTicks--;
            }

            double dist = this.distanceTo(target);
            if (dist <= 18.0D) {
                // 1. 月光ビーム（引き寄せとは独立して一定間隔で撃つ）
                if (this.beamCooldownTicks <= 0 && this.canUseMoonBeam()) {
                    this.spawnMoonBeams(serverLevel, target, strength);
                    this.tryApplyLunacy(target, strength);
                    // 三日月 65tick (6.5秒) → 満月 30tick (3.0秒)
                    this.beamCooldownTicks = (int) Mth.lerp(strength, 130.0F, 60.0F);
                }

                // 2. 潮汐（引き寄せ）：ビームとは別枠のクールダウンで発動
                if (this.pullCooldownTicks <= 0) {
                    // スライムに十分近い場合は引き寄せず、通り越し・ハメを防ぐ
                    if (dist > 2.5D) {
                        Vec3 toSlime = this.position().subtract(target.position());
                        Vec3 pullDir = new Vec3(toSlime.x, 0.0D, toSlime.z).normalize();

                        // 距離が遠いほど少し強く、近いほど弱くする（0.5〜1.0倍）
                        double distFactor = Mth.clamp(dist / 8.0D, 0.45D, 1.0D);
                        double pullPower = Mth.lerp(strength, 0.22D, 0.65D) * distFactor;

                        // ジャンプ中（空中）は上方向の力をほぼ加えず、吹き飛びを抑える
                        double pullUp = target.onGround() ? Mth.lerp(strength, 0.06D, 0.14D) : 0.02D;

                        // 既存の速度に丸ごと足しすぎないよう、水平速度を少し抑えてから加算
                        Vec3 curVel = target.getDeltaMovement();
                        target.setDeltaMovement(
                                curVel.x * 0.5D + pullDir.x * pullPower,
                                Math.max(curVel.y, pullUp),
                                curVel.z * 0.5D + pullDir.z * pullPower
                        );
                        target.hurtMarked = true;

                        serverLevel.playSound(null, this.getX(), this.getY(), this.getZ(),
                                SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.65F, Mth.lerp(strength, 1.4F, 1.05F));

                        this.tryApplyLunacy(target, strength);
                    }
                    // 三日月 140tick (7.0秒) → 満月 90tick (4.5秒)
                    this.pullCooldownTicks = (int) Mth.lerp(strength, 140.0F, 90.0F);
                }
            }
        }
    }

    /**
     * ビームを使える条件：夜 ＋ 空が見える（地上） ＋ 新月ではない
     */
    private boolean canUseMoonBeam() {
        var level = this.level();
        return !level.isDay()
                && !this.isNewMoon()
                && level.canSeeSky(this.blockPosition().above());
    }

    /**
     * 狂気デバフの付与判定（三日月 30% → 満月 90%）
     */
    private void tryApplyLunacy(LivingEntity target, float strength) {
        if (!LunacyEffect.isInMoonlight(target)) {
            return;
        }
        float chance = Mth.lerp(strength, 0.3F, 0.9F);
        if (this.random.nextFloat() < chance) {
            int duration = (int) Mth.lerp(strength, 100.0F, 260.0F);
            int amplifier = (strength >= 0.75F) ? 1 : 0;
            target.addEffect(new MobEffectInstance(ModEffects.LUNACY, duration, amplifier, false, true));
        }
    }

    private void spawnMoonBeams(ServerLevel level, LivingEntity target, float strength) {
        // 本数：1 → 2 → 4 → 6
        int beamCount;
        if (strength >= 1.0F) {
            beamCount = 6;
        } else if (strength >= 0.75F) {
            beamCount = 4;
        } else if (strength >= 0.5F) {
            beamCount = 2;
        } else {
            beamCount = 1;
        }

        // 威力：3.5 → 5.0 → 6.5 → 8.0
        float beamDamage = Mth.lerp(strength, 2.0F, 8.0F);

        // 予備動作：26tick(1.3s) → 22tick(1.1s) → 18tick(0.9s) → 14tick(0.7s)
        int telegraphTicks = (int) Mth.lerp(strength, 30.0F, 14.0F);

        for (int i = 0; i < beamCount; i++) {
            double offsetX = 0.0D;
            double offsetZ = 0.0D;

            if (i > 0) {
                if (beamCount >= 4) {
                    // 4本以上は1本目を足元、残りを円状に配置して逃げ道を塞ぐ
                    double angle = (Math.PI * 2.0D) * ((i - 1) / (double) (beamCount - 1)) + this.random.nextDouble() * 0.3D;
                    double radius = 2.2D + this.random.nextDouble() * 1.8D;
                    offsetX = Math.cos(angle) * radius;
                    offsetZ = Math.sin(angle) * radius;
                } else {
                    offsetX = (this.random.nextDouble() - 0.5D) * 4.5D;
                    offsetZ = (this.random.nextDouble() - 0.5D) * 4.5D;
                }
            }

            MoonBeamEntity beam = ModEntities.MOON_BEAM.create(level);
            if (beam != null) {
                beam.setPos(target.getX() + offsetX, target.getY(), target.getZ() + offsetZ);
                beam.setOwner(this);
                beam.setBeamDamage(beamDamage);
                beam.setTelegraphTicks(telegraphTicks);
                level.addFreshEntity(beam);
            }
        }
    }

    @Override
    public void jumpFromGround() {
        float strength = this.getMoonStrength();
        if (strength <= 0.0F) {
            super.jumpFromGround();
            return;
        }
        // 月齢が高いほど低重力でふわっと高く跳ぶ
        Vec3 vec3 = this.getDeltaMovement();
        this.setDeltaMovement(vec3.x, this.getJumpPower() * (1.0D + strength * 0.35D), vec3.z);
        this.hasImpulse = true;
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        if (this.getMoonStrength() > 0.0F) {
            return false;
        }
        return super.causeFallDamage(fallDistance, multiplier, source);
    }

    @Override
    protected @NotNull ParticleOptions getParticleType() {
        return new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ModItems.MOON_SLIME_BALL));
    }

    // --- 飛翔体吸収（月へ送り去って無効化。上空からは降らせない） ---

    public boolean tryAbsorbProjectile(Projectile projectile, @Nullable Entity attacker) {
        if (this.level().isClientSide || !(this.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        if (!projectile.isAlive() || projectile.getOwner() == this) {
            return false;
        }

        // 月へ転送したような音と光の演出
        this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.6F);
        this.playSound(SoundEvents.ENDERMAN_TELEPORT, 0.55F, 1.8F);
        serverLevel.sendParticles(
                ParticleTypes.END_ROD,
                this.getX(), this.getY(0.5D), this.getZ(),
                12, 0.25D, 0.35D, 0.25D, 0.08D
        );
        serverLevel.sendParticles(
                ParticleTypes.PORTAL,
                this.getX(), this.getY(0.5D), this.getZ(),
                10, 0.25D, 0.25D, 0.25D, 0.1D
        );

        projectile.discard();
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity direct = source.getDirectEntity();
        if (direct instanceof Projectile projectile) {
            if (this.tryAbsorbProjectile(projectile, source.getEntity())) {
                return false;
            }
        }
        return super.hurt(source, amount);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource damageSource, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, damageSource, recentlyHit);

        // バニラのスライム同様、最小サイズ（size == 1）を倒したときのみドロップ
        if (!this.isTiny()) {
            return;
        }

        float strength = this.getMoonStrength(); // 新月=0.0, 三日月=0.25, 半月=0.5, 十三夜=0.75, 満月=1.0

        // ドロップ率：新月 20% → 満月 100%
        float dropChance = 0.2F + strength * 0.8F;
        if (this.random.nextFloat() < dropChance) {
            int minCount;
            int maxCount;
            if (strength >= 1.0F) {
                minCount = 2;
                maxCount = 3;
            } else if (strength >= 0.5F) {
                minCount = 1;
                maxCount = 2;
            } else {
                minCount = 1;
                maxCount = 1;
            }

            int count = minCount + (maxCount > minCount ? this.random.nextInt(maxCount - minCount + 1) : 0);
            this.spawnAtLocation(new ItemStack(ModItems.MOON_SLIME_BALL, count));
        }
    }
}