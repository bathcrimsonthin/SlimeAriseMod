package com.bathcrimsonthin.slimearisemod.item;

import com.bathcrimsonthin.slimearisemod.entity.EarthSlimeAbilityHelper;
import com.bathcrimsonthin.slimearisemod.entity.EarthSlimeBallProjectile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public class EarthSlimeBallItem extends Item {

    public EarthSlimeBallItem(Properties properties) {
        // 2. スタックは64まで
        super(properties.stacksTo(64));
    }

    /**
     * 1. 固体ブロックに直接右クリックで使った場合
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();

        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            boolean triggered = EarthSlimeAbilityHelper.triggerAtTarget(
                    serverLevel,
                    context.getClickedPos(),
                    context.getClickedFace(),
                    player
            );
            if (triggered) {
                if (player == null || !player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                if (player != null) {
                    player.getCooldowns().addCooldown(this, 10);
                    player.awardStat(Stats.ITEM_USED.get(this));
                }
                return InteractionResult.CONSUME;
            }
        } else if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }

    /**
     * 1. 水・溶岩源への直接右クリック、または空中への投擲
     */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        // 水・溶岩は通常通りだとすり抜けるため、SOURCE_ONLY で液面レイキャストを行う
        BlockHitResult fluidHit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (fluidHit.getType() == HitResult.Type.BLOCK) {
            BlockPos hitPos = fluidHit.getBlockPos();
            if (!level.getFluidState(hitPos).isEmpty()) {
                if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
                    boolean triggered = EarthSlimeAbilityHelper.triggerAtTarget(
                            serverLevel,
                            hitPos,
                            fluidHit.getDirection(),
                            player
                    );
                    if (triggered) {
                        if (!player.getAbilities().instabuild) {
                            stack.shrink(1);
                        }
                        player.getCooldowns().addCooldown(this, 10);
                        player.awardStat(Stats.ITEM_USED.get(this));
                        return InteractionResultHolder.consume(stack);
                    }
                }
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
            }
        }

        // ブロック・液体に直接届かない場合は投擲物として発射
        level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.SNOWBALL_THROW,
                SoundSource.NEUTRAL,
                0.5F,
                0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F)
        );

        if (!level.isClientSide) {
            EarthSlimeBallProjectile projectile = new EarthSlimeBallProjectile(level, player);
            projectile.setItem(stack);
            projectile.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.35F, 1.0F);
            level.addFreshEntity(projectile);
        }

        player.awardStat(Stats.ITEM_USED.get(this));
        player.getCooldowns().addCooldown(this, 10);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}