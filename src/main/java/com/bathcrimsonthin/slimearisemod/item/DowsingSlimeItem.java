package com.bathcrimsonthin.slimearisemod.item;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

public class DowsingSlimeItem extends Item {

    private static final int SEARCH_RADIUS = 6400;
    private static final int HORIZONTAL_STEP = 32;
    private static final int VERTICAL_STEP = 64;
    private static final int COOLDOWN_TICKS = 30; // 1.5秒

    public DowsingSlimeItem(Properties properties) {
        super(properties);
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            BlockPos playerPos = player.blockPosition();
            Holder<Biome> currentBiome = serverLevel.getBiome(playerPos);

            boolean inSwamp = isSwampBiome(currentBiome);

            if (inSwamp) {
                // 沼地に到着している場合：真上に引っ張られ、パーティクルが全方位に散る
                Vec3 vel = player.getDeltaMovement();
                player.setDeltaMovement(vel.x * 0.5D, 0.58D, vel.z * 0.5D);
                player.hurtMarked = true;

                serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 0.9F, 1.25F);

                spawnBurstParticles(serverLevel, player);
            } else {
                // 最寄りの沼地（沼地 または マングローブの沼地）を検索
                Pair<BlockPos, Holder<Biome>> result = serverLevel.findClosestBiome3d(
                        DowsingSlimeItem::isSwampBiome,
                        playerPos,
                        SEARCH_RADIUS,
                        HORIZONTAL_STEP,
                        VERTICAL_STEP
                );

                if (result != null) {
                    BlockPos swampPos = result.getFirst();
                    double dx = (swampPos.getX() + 0.5D) - player.getX();
                    double dz = (swampPos.getZ() + 0.5D) - player.getZ();
                    double horizDist = Math.sqrt(dx * dx + dz * dz);

                    if (horizDist > 0.001D) {
                        double dirX = dx / horizDist;
                        double dirZ = dz / horizDist;

                        // 沼地の方角へ少し引っ張る（軽く浮きつつ前方へ）
                        player.push(dirX * 0.65D, 0.22D, dirZ * 0.65D);
                        player.hurtMarked = true;

                        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                                SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 0.9F, 1.1F);

                        // スライムパーティクルを沼地の方角に向かって飛び散らせる
                        spawnDirectionalParticles(serverLevel, player, dirX, dirZ);
                    }
                } else {
                    // 見つからなかった場合は低い音だけ鳴らす
                    serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.SLIME_HURT_SMALL, SoundSource.PLAYERS, 0.7F, 0.75F);
                }
            }

            // 耐久値を1消費（オフハンド対応）
            EquipmentSlot slot = (hand == InteractionHand.MAIN_HAND) ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
            stack.hurtAndBreak(1, player, slot);

            player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    private static boolean isSwampBiome(Holder<Biome> biome) {
        return biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP);
    }

    /**
     * 沼地の方角に向かってスライムパーティクルを飛び散らせる
     */
    private void spawnDirectionalParticles(ServerLevel level, Player player, double dirX, double dirZ) {
        double startX = player.getX() + dirX * 0.4D;
        double startY = player.getY(0.6D);
        double startZ = player.getZ() + dirZ * 0.4D;

        for (int i = 0; i < 16; i++) {
            double spreadX = (level.random.nextDouble() - 0.5D) * 0.25D;
            double spreadY = (level.random.nextDouble() - 0.5D) * 0.2D;
            double spreadZ = (level.random.nextDouble() - 0.5D) * 0.25D;
            double speed = 0.25D + level.random.nextDouble() * 0.35D;

            // count = 0 にすると deltaX/Y/Z がそのまま速度ベクトルになる
            level.sendParticles(
                    ParticleTypes.ITEM_SLIME,
                    startX + spreadX, startY + spreadY, startZ + spreadZ,
                    0,
                    dirX * speed + spreadX * 0.3D,
                    0.08D + spreadY * 0.3D,
                    dirZ * speed + spreadZ * 0.3D,
                    1.0D
            );
        }
    }

    /**
     * 沼地到着時：スライムパーティクルを全方位に散らす
     */
    private void spawnBurstParticles(ServerLevel level, Player player) {
        double centerX = player.getX();
        double centerY = player.getY(0.6D);
        double centerZ = player.getZ();

        for (int i = 0; i < 24; i++) {
            double angle = (Math.PI * 2.0D) * (i / 24.0D) + (level.random.nextDouble() - 0.5D) * 0.2D;
            double speed = 0.18D + level.random.nextDouble() * 0.22D;
            double vx = Math.cos(angle) * speed;
            double vz = Math.sin(angle) * speed;
            double vy = 0.15D + level.random.nextDouble() * 0.2D;

            level.sendParticles(
                    ParticleTypes.ITEM_SLIME,
                    centerX, centerY, centerZ,
                    0,
                    vx, vy, vz,
                    1.0D
            );
        }
    }
}