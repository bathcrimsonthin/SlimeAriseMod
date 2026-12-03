package com.bathcrimsonthin.slimearisemod.entity;

import com.bathcrimsonthin.slimearisemod.item.ModItems;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

public class SlimeArrowEntity extends AbstractArrow {

    private static final int MAX_BOUNCES = 2;
    private static final double BOUNCE_RESTITUTION = 0.86D;
    private static final double TRICKSHOT_SEEK_RADIUS = 10.0D;
    private static final double TRICKSHOT_WIDE_ANGLE_DEGREES = 60.0D;
    private static final double TRICKSHOT_NARROW_ANGLE_DEGREES = 40.0D;

    private int bounceCount = 0;

    public SlimeArrowEntity(EntityType<? extends SlimeArrowEntity> entityType, Level level) {
        super(entityType, level);
    }

    public SlimeArrowEntity(Level level, double x, double y, double z, ItemStack pickupItemStack, @Nullable ItemStack firedFromWeapon) {
        super(ModEntities.SLIME_ARROW, x, y, z, level, pickupItemStack, firedFromWeapon);
    }

    public SlimeArrowEntity(Level level, LivingEntity owner, ItemStack pickupItemStack, @Nullable ItemStack firedFromWeapon) {
        super(ModEntities.SLIME_ARROW, owner, level, pickupItemStack, firedFromWeapon);
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(ModItems.SLIME_ARROW);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (!super.canHitEntity(entity)) {
            return false;
        }
        Entity owner = this.getOwner();
        if (entity == owner && this.bounceCount > 0) {
            return false;
        }
        if (AlliedSlimeHelper.isAlliedSlime(entity)) {
            return false;
        }
        if (owner != null) {
            if (AlliedSlimeHelper.isAlliedTo(entity, owner.getUUID())) {
                return false;
            }
            if (entity instanceof OwnableEntity ownable && owner.getUUID().equals(ownable.getOwnerUUID())) {
                return false;
            }
        }
        return true;
    }

    @Override
    public void tick() {
        super.tick();

        // 飛翔中の小さな粘液軌跡パーティクル（バウンド後は少し濃くなる）
        if (this.level().isClientSide) {
            if (!this.inGround && (this.bounceCount > 0 || this.tickCount % 2 == 0)) {
                Vec3 vel = this.getDeltaMovement();
                this.level().addParticle(
                        ParticleTypes.ITEM_SLIME,
                        this.getX() - vel.x * 0.25D,
                        this.getY() - vel.y * 0.25D,
                        this.getZ() - vel.z * 0.25D,
                        0.0D,
                        0.0D,
                        0.0D
                );
            }
            return;
        }

        // 足元バウンド直後など、細いレイキャストをすり抜けやすい至近距離の生物をAABB重なり判定で補完する
        if (!this.inGround && this.bounceCount > 0) {
            this.tryHitOverlappingEntity(0.22D);
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        Vec3 motion = this.getDeltaMovement();

        if (this.bounceCount < MAX_BOUNCES && motion.lengthSqr() >= 0.04D) {
            Direction face = result.getDirection();
            Vec3 normal = Vec3.atLowerCornerOf(face.getNormal());

            // 入射ベクトルをヒット面の法線で反射し、反発係数を掛ける
            double dot = motion.dot(normal);
            Vec3 reflected = motion.subtract(normal.scale(2.0D * dot)).scale(BOUNCE_RESTITUTION);

            // 同じブロックへ即座に再衝突しないよう表面から少し押し出す
            Vec3 hitPos = result.getLocation().add(normal.scale(0.06D));
            this.setPos(hitPos.x, hitPos.y, hitPos.z);

            this.inGround = false;
            this.bounceCount++;

            // バウンドごとの基礎ダメージ倍率（1バウンド: 1.15倍, 2バウンド: 1.3倍）
            double damageStepMultiplier = (this.bounceCount == 1) ? 1.15D : (1.30D / 1.15D);
            this.setBaseDamage(this.getBaseDamage() * damageStepMultiplier);

            // トリックショット：接触した面の向きに応じた楕円錐範囲内の生物へ自動照準補正
            Vec3 finalVelocity = reflected;
            boolean lockedTarget = false;
            if (this.level() instanceof ServerLevel serverLevel) {
                LivingEntity target = this.findTrickshotTarget(serverLevel, hitPos, reflected, face);
                if (target != null) {
                    finalVelocity = this.computeAimedVelocity(hitPos, target, reflected.length());
                    lockedTarget = true;
                }
            }

            this.setDeltaMovement(finalVelocity);

            // 矢の向きを反射後の進行方向に更新
            double horizDist = finalVelocity.horizontalDistance();
            this.setYRot((float) (Mth.atan2(finalVelocity.x, finalVelocity.z) * (180.0D / Math.PI)));
            this.setXRot((float) (Mth.atan2(finalVelocity.y, horizDist) * (180.0D / Math.PI)));
            this.yRotO = this.getYRot();
            this.xRotO = this.getXRot();

            if (!this.level().isClientSide) {
                float pitch = (lockedTarget ? 1.35F : 1.15F) + this.bounceCount * 0.15F;
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SLIME_JUMP, SoundSource.NEUTRAL, 0.9F, pitch);

                if (this.level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(
                            ParticleTypes.ITEM_SLIME,
                            hitPos.x,
                            hitPos.y,
                            hitPos.z,
                            lockedTarget ? 14 : 8,
                            0.14D,
                            0.14D,
                            0.14D,
                            0.07D
                    );
                    if (lockedTarget) {
                        serverLevel.sendParticles(
                                ParticleTypes.ENCHANTED_HIT,
                                hitPos.x,
                                hitPos.y,
                                hitPos.z,
                                8,
                                0.15D,
                                0.15D,
                                0.15D,
                                0.08D
                        );
                    }
                }

                // モブの足元でバウンドした瞬間に当たり判定へ重なっている場合は即座に命中させる
                this.tryHitOverlappingEntity(0.28D);
            }
            return;
        }

        super.onHitBlock(result);
    }

    private boolean tryHitOverlappingEntity(double expand) {
        if (this.isRemoved() || this.inGround) {
            return false;
        }
        AABB checkBox = this.getBoundingBox().inflate(expand);
        List<LivingEntity> candidates = this.level().getEntitiesOfClass(
                LivingEntity.class,
                checkBox,
                entity -> entity.isAlive() && this.canHitEntity(entity)
        );
        if (candidates.isEmpty()) {
            return false;
        }
        candidates.sort(Comparator.comparingDouble(this::distanceToSqr));
        this.onHitEntity(new EntityHitResult(candidates.get(0)));
        return true;
    }

    @Nullable
    private LivingEntity findTrickshotTarget(ServerLevel serverLevel, Vec3 origin, Vec3 reflectedDir, Direction hitFace) {
        Entity owner = this.getOwner();
        Vec3 forward = reflectedDir.normalize();
        AABB searchBox = new AABB(
                origin.x - TRICKSHOT_SEEK_RADIUS, origin.y - TRICKSHOT_SEEK_RADIUS, origin.z - TRICKSHOT_SEEK_RADIUS,
                origin.x + TRICKSHOT_SEEK_RADIUS, origin.y + TRICKSHOT_SEEK_RADIUS, origin.z + TRICKSHOT_SEEK_RADIUS
        );

        List<LivingEntity> candidates = serverLevel.getEntitiesOfClass(
                LivingEntity.class,
                searchBox,
                entity -> entity.isAlive()
                        && entity != owner
                        && !(entity instanceof ArmorStand)
                        && !(entity instanceof Player player && (player.isCreative() || player.isSpectator()))
                        && this.canHitEntity(entity)
                        && entity.distanceToSqr(origin) <= TRICKSHOT_SEEK_RADIUS * TRICKSHOT_SEEK_RADIUS
                        && this.isWithinSeekCone(origin, forward, entity.getBoundingBox().getCenter(), hitFace)
                        && this.hasClearLineFrom(serverLevel, origin, entity.getBoundingBox().getCenter())
        );

        if (candidates.isEmpty()) {
            return null;
        }
        candidates.sort(Comparator.comparingDouble(entity -> entity.distanceToSqr(origin)));
        return candidates.get(0);
    }

    private boolean isWithinSeekCone(Vec3 origin, Vec3 normalizedForward, Vec3 targetCenter, Direction hitFace) {
        Vec3 toTarget = targetCenter.subtract(origin);
        if (toTarget.lengthSqr() < 1.0E-6D) {
            return true;
        }
        Vec3 dir = toTarget.normalize();

        double forwardDot = normalizedForward.dot(dir);
        if (forwardDot <= 0.0D) {
            return false;
        }

        // 反射方向を基準としたローカル直交基底（水平右方向・垂直上方向）を構築
        Vec3 worldUp = new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 right = normalizedForward.cross(worldUp);
        if (right.lengthSqr() < 1.0E-6D) {
            // 真上・真下へ反射した場合のフォールバック基準軸
            right = normalizedForward.cross(new Vec3(1.0D, 0.0D, 0.0D));
        }
        right = right.normalize();
        Vec3 up = right.cross(normalizedForward).normalize();

        double localRight = dir.dot(right);
        double localUp = dir.dot(up);

        // 上下面（床・天井）接触時は上下60°・左右40°、側面（壁）接触時は左右60°・上下40°
        boolean isTopOrBottom = hitFace.getAxis() == Direction.Axis.Y;
        double maxHorizDeg = isTopOrBottom ? TRICKSHOT_NARROW_ANGLE_DEGREES : TRICKSHOT_WIDE_ANGLE_DEGREES;
        double maxVertDeg = isTopOrBottom ? TRICKSHOT_WIDE_ANGLE_DEGREES : TRICKSHOT_NARROW_ANGLE_DEGREES;

        double horizAngleRad = Math.atan2(Math.abs(localRight), forwardDot);
        double vertAngleRad = Math.atan2(Math.abs(localUp), forwardDot);

        double normH = horizAngleRad / Math.toRadians(maxHorizDeg);
        double normV = vertAngleRad / Math.toRadians(maxVertDeg);

        // 楕円錐の内部に収まっているかを判定
        return (normH * normH + normV * normV) <= 1.0D;
    }

    private boolean hasClearLineFrom(ServerLevel serverLevel, Vec3 start, Vec3 end) {
        BlockHitResult clip = serverLevel.clip(new ClipContext(
                start,
                end,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                this
        ));
        return clip.getType() == HitResult.Type.MISS;
    }

    private Vec3 computeAimedVelocity(Vec3 origin, LivingEntity target, double currentSpeed) {
        Vec3 targetCenter = target.getBoundingBox().getCenter();
        double dx = targetCenter.x - origin.x;
        double dz = targetCenter.z - origin.z;
        double horizDist = Math.sqrt(dx * dx + dz * dz);

        // 重力による落下分を少し上向きに補正して胴体へ当てる（速度は減衰後の値をそのまま維持）
        double gravityLift = horizDist * 0.045D;
        Vec3 aimVec = new Vec3(dx, (targetCenter.y - origin.y) + gravityLift, dz);

        if (aimVec.lengthSqr() < 1.0E-6D) {
            return new Vec3(0.0D, currentSpeed, 0.0D);
        }

        return aimVec.normalize().scale(currentSpeed);
    }

    @Override
    protected void doPostHurtEffects(LivingEntity target) {
        super.doPostHurtEffects(target);

        boolean isTrickshot = this.bounceCount >= 1;

        // トリックショット成功時は移動速度低下 II（5秒）、通常命中は移動速度低下 I（3秒）
        if (isTrickshot) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1));
        } else {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0));
        }

        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    ParticleTypes.ITEM_SLIME,
                    target.getX(),
                    target.getY(0.5D),
                    target.getZ(),
                    isTrickshot ? 18 : 12,
                    0.28D,
                    0.28D,
                    0.28D,
                    0.09D
            );

            if (isTrickshot) {
                serverLevel.sendParticles(
                        ParticleTypes.CRIT,
                        target.getX(),
                        target.getY(0.6D),
                        target.getZ(),
                        16,
                        0.3D,
                        0.3D,
                        0.3D,
                        0.15D
                );
                serverLevel.playSound(null, target.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7F, 1.35F);
            }

            serverLevel.playSound(null, target.blockPosition(), SoundEvents.SLIME_SQUISH_SMALL, SoundSource.NEUTRAL, 0.9F, isTrickshot ? 1.3F : 1.1F);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("BounceCount", this.bounceCount);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("BounceCount")) {
            this.bounceCount = tag.getInt("BounceCount");
        }
    }
}