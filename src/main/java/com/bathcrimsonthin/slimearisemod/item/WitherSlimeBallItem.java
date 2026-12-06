package com.bathcrimsonthin.slimearisemod.item;

import com.bathcrimsonthin.slimearisemod.advancement.ModCriteriaTriggers;
import com.bathcrimsonthin.slimearisemod.effect.ModEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class WitherSlimeBallItem extends Item {

    public static final FoodProperties WITHER_SLIME_BALL_FOOD = new FoodProperties.Builder()
            .nutrition(0)
            .saturationModifier(0.0F)
            .alwaysEdible()
            .build();

    public WitherSlimeBallItem(Properties properties) {
        super(properties.food(WITHER_SLIME_BALL_FOOD));
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 24;
    }

    @Override
    public @NotNull ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity livingEntity) {
        ItemStack resultStack = super.finishUsingItem(stack, level, livingEntity);

        if (!level.isClientSide) {
            ItemStack headStack = livingEntity.getItemBySlot(EquipmentSlot.HEAD);

            if (headStack.is(Items.WITHER_SKELETON_SKULL)) {
                // ウィザースケルトンの頭を被っている場合：15秒間「凋落の憑依」を付与（頭装備を外しても持続）
                livingEntity.addEffect(new MobEffectInstance(ModEffects.WITHER_POSSESSION, 300, 0, false, true, true));

                level.playSound(
                        null,
                        livingEntity.getX(),
                        livingEntity.getY(),
                        livingEntity.getZ(),
                        SoundEvents.WITHER_SPAWN,
                        SoundSource.PLAYERS,
                        0.55F,
                        1.4F
                );

                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(
                            ParticleTypes.LARGE_SMOKE,
                            livingEntity.getX(),
                            livingEntity.getY(0.8D),
                            livingEntity.getZ(),
                            18,
                            0.35D, 0.35D, 0.35D,
                            0.05D
                    );
                }
                ModCriteriaTriggers.onEatWitherSlimeBall(livingEntity);
            } else {
                // 被っていない場合：ウィザー状態を付与（10秒）
                livingEntity.addEffect(new MobEffectInstance(MobEffects.WITHER, 200, 0));
            }
        }

        return resultStack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
//        tooltipComponents.add(
//                Component.translatable("item.slimearisemod.wither_slime_ball.tooltip")
//                        .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)
//        );
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}