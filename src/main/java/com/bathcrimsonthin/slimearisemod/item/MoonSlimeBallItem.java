package com.bathcrimsonthin.slimearisemod.item;

import com.bathcrimsonthin.slimearisemod.entity.ModEntities;
import com.bathcrimsonthin.slimearisemod.entity.MoonBeamEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

public class MoonSlimeBallItem extends Item {

    private static final double MAX_RANGE = 30.0D;

    public MoonSlimeBallItem(Properties properties) {
        super(properties);
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        // 1. 30ブロック先までエンティティ＆ブロックのレイキャスト
        Vec3 targetPos = getTargetPosition(level, player, MAX_RANGE);
        if (targetPos == null) {
            return InteractionResultHolder.pass(stack);
        }

        // 2. 発動条件チェック（夜 ＋ 新月ではない ＋ 対象の上空が見える）
        BlockPos checkPos = BlockPos.containing(targetPos).above();
        boolean canUse = !level.isDay()
                && level.getMoonPhase() != 4
                && level.canSeeSky(checkPos);

        if (!canUse) {
            if (!level.isClientSide) {
                player.displayClientMessage(
                        Component.translatable("message.slimearisemod.moon_slime_ball.cannot_use"),
                        true
                );
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.5F, 0.6F);
            }
            return InteractionResultHolder.fail(stack);
        }

        // 3. サーバー側で月齢に応じた MoonBeamEntity を召喚
        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            float strength = getMoonStrength(serverLevel);
            spawnMoonBeams(serverLevel, player, targetPos, strength);

            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ENDER_EYE_LAUNCH, SoundSource.PLAYERS, 0.7F, 1.4F);

            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            player.getCooldowns().addCooldown(this, 15);
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /**
     * プレイヤーの視線先（最大30ブロック）にあるエンティティまたはブロックの座標を取得する
     */
    private static Vec3 getTargetPosition(Level level, Player player, double maxRange) {
        Vec3 eyePos = player.getEyePosition();
        Vec3 lookVec = player.getLookAngle();
        Vec3 endPos = eyePos.add(lookVec.scale(maxRange));

        // まずブロックへのレイキャストで距離上限を求める
        BlockHitResult blockHit = level.clip(new ClipContext(
                eyePos, endPos, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player
        ));
        double maxEntityDistSq = maxRange * maxRange;
        Vec3 blockEnd = endPos;
        if (blockHit.getType() != HitResult.Type.MISS) {
            blockEnd = blockHit.getLocation();
            maxEntityDistSq = eyePos.distanceToSqr(blockEnd);
        }

        // 次にエンティティ（モブ）へのレイキャスト
        AABB searchBox = player.getBoundingBox().expandTowards(lookVec.scale(maxRange)).inflate(1.0D);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                player,
                eyePos,
                blockEnd,
                searchBox,
                e -> !e.isSpectator() && e.isPickable() && e instanceof LivingEntity,
                maxEntityDistSq
        );

        if (entityHit != null) {
            return entityHit.getEntity().position();
        }
        if (blockHit.getType() != HitResult.Type.MISS) {
            return blockHit.getLocation();
        }
        return null;
    }

    private static float getMoonStrength(Level level) {
        int phase = level.getMoonPhase();
        int distFromNewMoon = Math.abs(phase - 4);
        return Mth.clamp(distFromNewMoon / 4.0F, 0.0F, 1.0F);
    }

    /**
     * MoonSlimeEntity と全く同じ仕様（本数・威力・予備動作）でビームを落とす
     */
    private static void spawnMoonBeams(ServerLevel level, Player owner, Vec3 targetPos, float strength) {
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

        float beamDamage = Mth.lerp(strength, 2.0F, 8.0F);
        int telegraphTicks = (int) Mth.lerp(strength, 30.0F, 14.0F);

        for (int i = 0; i < beamCount; i++) {
            double offsetX = 0.0D;
            double offsetZ = 0.0D;

            if (i > 0) {
                if (beamCount >= 4) {
                    double angle = (Math.PI * 2.0D) * ((i - 1) / (double) (beamCount - 1)) + level.random.nextDouble() * 0.3D;
                    double radius = 2.2D + level.random.nextDouble() * 1.8D;
                    offsetX = Math.cos(angle) * radius;
                    offsetZ = Math.sin(angle) * radius;
                } else {
                    offsetX = (level.random.nextDouble() - 0.5D) * 4.5D;
                    offsetZ = (level.random.nextDouble() - 0.5D) * 4.5D;
                }
            }

            MoonBeamEntity beam = ModEntities.MOON_BEAM.create(level);
            if (beam != null) {
                beam.setPos(targetPos.x + offsetX, targetPos.y, targetPos.z + offsetZ);
                beam.setOwner(owner);
                beam.setBeamDamage(beamDamage);
                beam.setTelegraphTicks(telegraphTicks);
                level.addFreshEntity(beam);
            }
        }
    }
}