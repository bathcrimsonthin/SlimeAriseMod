package com.bathcrimsonthin.slimearisemod.item;

import com.bathcrimsonthin.slimearisemod.advancement.ModCriteriaTriggers;
import com.bathcrimsonthin.slimearisemod.entity.ThrownEnderSlimeBall;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

public class EnderSlimeBallItem extends Item implements ProjectileItem {

    private static final float THROW_SPEED = 0.78F;
    private static final int THROW_COOLDOWN_TICKS = 8; // 0.4秒（空中・1バウンド目でも即ワープを入力可能）
    private static final int WARP_COOLDOWN_TICKS = 20; // 1.0秒

    public EnderSlimeBallItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack itemStack = player.getItemInHand(hand);

        // スニーク中でなければ、飛行中の自分のボールを探して「引き寄せ即ワープ」を優先する
        if (!player.isShiftKeyDown()) {
            ThrownEnderSlimeBall activeBall = findActiveOwnedBall(level, player);
            if (activeBall != null) {
                player.getCooldowns().addCooldown(this, WARP_COOLDOWN_TICKS);

                if (!level.isClientSide) {
                    activeBall.warpOwnerImmediately();
                }

                player.awardStat(Stats.ITEM_USED.get(this));
                itemStack.consume(1, player);
                return InteractionResultHolder.sidedSuccess(itemStack, level.isClientSide());
            }
        }

        // 新規投擲（エンダーパールより初速を抑え、バウンドごとに飛距離が伸びる）
        level.playSound(
                null,
                player.getX(),
                player.getY(),
                player.getZ(),
                SoundEvents.ENDER_PEARL_THROW,
                SoundSource.NEUTRAL,
                0.5F,
                0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F)
        );
        player.getCooldowns().addCooldown(this, THROW_COOLDOWN_TICKS);

        if (!level.isClientSide) {
            ThrownEnderSlimeBall projectile = new ThrownEnderSlimeBall(level, player);
            projectile.setItem(itemStack);
            projectile.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, THROW_SPEED, 1.0F);
            level.addFreshEntity(projectile);
            ModCriteriaTriggers.onThrowEnderSlimeBall(player);
        }

        player.awardStat(Stats.ITEM_USED.get(this));
        itemStack.consume(1, player);
        return InteractionResultHolder.sidedSuccess(itemStack, level.isClientSide());
    }

    @Nullable
    private static ThrownEnderSlimeBall findActiveOwnedBall(Level level, Player player) {
        List<ThrownEnderSlimeBall> ownedBalls = level.getEntitiesOfClass(
                ThrownEnderSlimeBall.class,
                player.getBoundingBox().inflate(128.0D),
                ball -> ball.isAlive() && ball.getOwner() == player
        );
        if (ownedBalls.isEmpty()) {
            return null;
        }
        // 複数飛んでいる場合は最も新しく投げたボールを対象にする
        ownedBalls.sort(Comparator.comparingInt(ball -> ball.tickCount));
        return ownedBalls.get(0);
    }

    @Override
    public Projectile asProjectile(Level level, Position pos, ItemStack stack, Direction direction) {
        ThrownEnderSlimeBall projectile = new ThrownEnderSlimeBall(level, pos.x(), pos.y(), pos.z());
        projectile.setItem(stack);
        return projectile;
    }

//    @Override
//    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
//        tooltipComponents.add(
//                Component.translatable("item.slimearisemod.ender_slime_ball.tooltip.1").withStyle(ChatFormatting.DARK_AQUA)
//        );
//        tooltipComponents.add(
//                Component.translatable("item.slimearisemod.ender_slime_ball.tooltip.2").withStyle(ChatFormatting.GRAY)
//        );
//        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
//    }
}