package com.bathcrimsonthin.slimearisemod.item;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

public class HowlingHornItem extends Item {

    private static final long TICKS_PER_DAY = 24000L;
    private static final int MOON_PHASE_COUNT = 8;

    public HowlingHornItem(Properties properties) {
        super(properties);
    }

    @Override
    public @NotNull UseAnim getUseAnimation(@NotNull ItemStack stack) {
        return UseAnim.TOOT_HORN;
    }

    @Override
    public int getUseDuration(@NotNull ItemStack stack, @NotNull net.minecraft.world.entity.LivingEntity entity) {
        return 40;
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        player.startUsingItem(hand);

        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            boolean isSneaking = player.isShiftKeyDown();
            ServerLevel overworld = serverLevel.getServer().overworld();

            long currentDayTime = overworld.getDayTime();
            long timeOfDay = currentDayTime % TICKS_PER_DAY;
            int currentPhase = overworld.getMoonPhase();

            int targetPhase;
            long daysToAdd;
            float pitch;
            float volume;

            if (isSneaking) {
                // スニーク時：月齢を +1 段階進める
                targetPhase = (currentPhase + 1) % MOON_PHASE_COUNT;
                daysToAdd = 1L;
                pitch = 1.15F;
                volume = 1.2F;
            } else {
                // 通常時：一発で満月（phase 0）へ
                targetPhase = 0;
                int diff = (MOON_PHASE_COUNT - currentPhase) % MOON_PHASE_COUNT;
                daysToAdd = diff;
                pitch = 0.78F;
                volume = 1.8F;
            }

            long newDayTime = currentDayTime + (daysToAdd * TICKS_PER_DAY);
            // 念のため時刻のズレを防ぐ
            newDayTime = (newDayTime / TICKS_PER_DAY) * TICKS_PER_DAY + timeOfDay;
            overworld.setDayTime(newDayTime);

            // オオカミの遠吠え演出
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.WOLF_HOWL, SoundSource.PLAYERS, volume, pitch);
            serverLevel.sendParticles(ParticleTypes.END_ROD,
                    player.getX(), player.getEyeY() + 0.3D, player.getZ(),
                    16, 0.5D, 0.4D, 0.5D, 0.05D);

            // アクションバーに現在の月齢を表示
            player.displayClientMessage(
                    Component.translatable("message.slimearisemod.howling_horn.phase_" + targetPhase),
                    true
            );

            player.getCooldowns().addCooldown(this, 60); // 3秒クールダウン
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}