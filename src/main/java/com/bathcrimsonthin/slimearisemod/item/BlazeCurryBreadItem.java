package com.bathcrimsonthin.slimearisemod.item;

import com.bathcrimsonthin.slimearisemod.effect.ModEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class BlazeCurryBreadItem extends Item {

    public static final FoodProperties BLAZE_CURRY_BREAD_FOOD = new FoodProperties.Builder()
            .nutrition(12)
            .saturationModifier(0.85F)
            .build();

    public BlazeCurryBreadItem(Properties properties) {
        super(properties);
    }

    @Override
    public @NotNull ItemStack finishUsingItem(ItemStack itemStack, Level level, LivingEntity livingEntity) {
        if (!level.isClientSide) {
            // 15秒間「超激辛（螺旋火球＆スニーク貫通熱線）」＋ 火炎耐性 ＋ 移動速度上昇
            livingEntity.addEffect(new MobEffectInstance(ModEffects.SPICY_BREATH, 300, 1, false, true, true));
            livingEntity.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 400, 0, false, false, true));
            livingEntity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 300, 0, false, false, true));

            level.playSound(null, livingEntity.getX(), livingEntity.getY(), livingEntity.getZ(),
                    SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.65F, 1.35F);

            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.FLAME,
                        livingEntity.getX(), livingEntity.getY(0.7D), livingEntity.getZ(),
                        24, 0.35D, 0.35D, 0.35D, 0.12D);
            }
        }
        return super.finishUsingItem(itemStack, level, livingEntity);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 40; // 2.0秒（パンより少し長く、大技前の溜め演出）
    }

//    @Override
//    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
//        tooltipComponents.add(Component.translatable("item.slimearisemod.blaze_curry_bread.desc1")
//                .withStyle(ChatFormatting.GOLD));
//        tooltipComponents.add(Component.translatable("item.slimearisemod.blaze_curry_bread.desc2")
//                .withStyle(ChatFormatting.RED));
//    }
}