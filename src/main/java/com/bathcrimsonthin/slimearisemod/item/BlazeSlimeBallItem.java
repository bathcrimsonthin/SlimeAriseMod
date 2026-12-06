package com.bathcrimsonthin.slimearisemod.item;

import com.bathcrimsonthin.slimearisemod.effect.ModEffects;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

public class BlazeSlimeBallItem extends Item {
    public BlazeSlimeBallItem(Properties properties) {
        super(properties);
    }

    @Override
    public @NotNull ItemStack finishUsingItem(ItemStack itemStack, Level level, LivingEntity livingEntity) {
        if (!level.isClientSide) {
            // 8秒間「激辛（火球自動発射）」＋ 火炎耐性を付与
            livingEntity.addEffect(new MobEffectInstance(ModEffects.SPICY_BREATH, 160, 0, false, true, true));
            livingEntity.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200, 0, false, false, true));

            level.playSound(null, livingEntity.getX(), livingEntity.getY(), livingEntity.getZ(),
                    SoundEvents.BLAZE_AMBIENT, SoundSource.PLAYERS, 0.8F, 1.3F);
        }
        return super.finishUsingItem(itemStack, level, livingEntity);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 24;
    }
}