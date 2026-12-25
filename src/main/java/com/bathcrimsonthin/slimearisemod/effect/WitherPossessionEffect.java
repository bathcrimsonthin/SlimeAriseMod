package com.bathcrimsonthin.slimearisemod.effect;

import com.mojang.math.Transformation;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class WitherPossessionEffect extends MobEffect {

    private static final double GAZE_RANGE = 28.0D;
    private static final int GAZE_LOCK_TICKS = 2;       // 0.1秒凝視でロックオン
    private static final int ATTACK_COOLDOWN_TICKS = 36;  // 1.8秒ごとに1セット（最大3発）砲撃可能
    private static final String FUNNEL_TAG = "slimearisemod_wither_funnel";

    private static final Map<UUID, PossessionState> STATES = new ConcurrentHashMap<>();

    static {
        // 1. サーバーの毎ティック終了時に、エフェクト切れ・死亡・ログアウト済みの頭を消去
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (STATES.isEmpty()) {
                return;
            }
            STATES.entrySet().removeIf(entry -> {
                UUID ownerUuid = entry.getKey();
                PossessionState state = entry.getValue();
                LivingEntity owner = findLivingEntityAcrossLevels(server, ownerUuid);
                if (owner == null || !owner.isAlive() || !owner.hasEffect(ModEffects.WITHER_POSSESSION)) {
                    state.discardDisplaysAcrossLevels(server);
                    return true;
                }
                return false;
            });
        });

        // 2. プレイヤーがワールドから切断・ログアウトした瞬間に即座に頭を消去（セーブ前に実行）
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID playerUuid = handler.getPlayer().getUUID();
            PossessionState state = STATES.remove(playerUuid);
            if (state != null) {
                state.discardDisplaysAcrossLevels(server);
            }
        });

        // 3. サーバー停止（シングルプレイのワールド終了）時に残存する全ての頭を消去
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            STATES.values().forEach(state -> state.discardDisplaysAcrossLevels(server));
            STATES.clear();
            for (ServerLevel level : server.getAllLevels()) {
                for (Entity entity : level.getAllEntities()) {
                    if (entity.getTags().contains(FUNNEL_TAG)) {
                        entity.discard();
                    }
                }
            }
        });

        // 4. 強制終了や過去バージョンでワールドデータに保存されてしまった孤立ファンネルがロードされた瞬間に消去
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof Display.ItemDisplay && entity.getTags().contains(FUNNEL_TAG)) {
                if (!isTrackedDisplay(entity.getUUID())) {
                    entity.discard();
                }
            }
        });
    }

    public WitherPossessionEffect(MobEffectCategory category, int color) {
        super(category, color);
    }

    private static boolean isTrackedDisplay(UUID displayUuid) {
        for (PossessionState state : STATES.values()) {
            for (UUID tracked : state.displayEntityUuids) {
                if (displayUuid.equals(tracked)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static LivingEntity findLivingEntityAcrossLevels(MinecraftServer server, UUID uuid) {
        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(uuid);
            if (entity instanceof LivingEntity living) {
                return living;
            }
        }
        return null;
    }

    public static void clearState(ServerLevel level, UUID uuid) {
        PossessionState state = STATES.remove(uuid);
        if (state != null) {
            state.discardDisplaysAcrossLevels(level.getServer());
        }
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide || !(entity.level() instanceof ServerLevel serverLevel)) {
            return true;
        }

        PossessionState state = STATES.computeIfAbsent(entity.getUUID(), k -> new PossessionState());
        state.lastSeenTick = serverLevel.getGameTime();

        // 1. プレイヤーの周囲を周回する3Dウィザー頭ファンネル＋魂エフェクトを更新
        LivingEntity aimTarget = null;
        if (state.lockedTargetId != -1) {
            Entity e = serverLevel.getEntity(state.lockedTargetId);
            if (e instanceof LivingEntity living && living.isAlive()) {
                aimTarget = living;
            }
        } else if (state.gazingTargetId != -1) {
            Entity e = serverLevel.getEntity(state.gazingTargetId);
            if (e instanceof LivingEntity living && living.isAlive()) {
                aimTarget = living;
            }
        }
        updateFloatingSkullFunnels(serverLevel, entity, state, aimTarget);

        if (state.cooldownTicks > 0) {
            state.cooldownTicks--;
        }

        // 2. ロックオン済みの時間差ファンネル砲撃の処理
        if (state.queuedShots > 0) {
            if (state.shotDelayTicks > 0) {
                state.shotDelayTicks--;
            } else {
                Entity lockedTarget = serverLevel.getEntity(state.lockedTargetId);
                if (lockedTarget instanceof LivingEntity target && target.isAlive()) {
                    fireFunnelSkull(serverLevel, entity, target, state, state.shotIndex);
                    state.shotIndex++;
                    state.queuedShots--;
                    state.shotDelayTicks = 4; // 0.2秒間隔で3基が順番に射出
                } else {
                    state.queuedShots = 0;
                    state.lockedTargetId = -1;
                }
            }
            return true;
        } else {
            state.lockedTargetId = -1;
        }

        // 3. 視線によるターゲット捕捉（凝視ロックオン）
        if (state.cooldownTicks <= 0) {
            LivingEntity gazedTarget = findGazedTarget(entity);
            if (gazedTarget != null) {
                if (gazedTarget.getId() == state.gazingTargetId) {
                    state.gazeTicks++;
                    if (state.gazeTicks % 3 == 0) {
                        serverLevel.sendParticles(ParticleTypes.SOUL,
                                gazedTarget.getX(), gazedTarget.getY(0.5D), gazedTarget.getZ(),
                                2, 0.3D, 0.3D, 0.3D, 0.02D);
                    }

                    if (state.gazeTicks >= GAZE_LOCK_TICKS) {
                        state.lockedTargetId = gazedTarget.getId();
                        state.queuedShots = 3;
                        state.shotIndex = 0;
                        state.shotDelayTicks = 0;
                        state.gazeTicks = 0;
                        state.gazingTargetId = -1;
                        state.cooldownTicks = ATTACK_COOLDOWN_TICKS;

                        serverLevel.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                                SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 0.65F, 1.5F);
                    }
                } else {
                    state.gazingTargetId = gazedTarget.getId();
                    state.gazeTicks = 1;
                }
            } else {
                state.gazingTargetId = -1;
                state.gazeTicks = 0;
            }
        }

        return true;
    }

    /**
     * 3体の ItemDisplay（ウィザースケルトンの頭）を生成・追従・回転させ、魂パーティクルを纏わせる
     */
    private void updateFloatingSkullFunnels(ServerLevel level, LivingEntity owner, PossessionState state, LivingEntity aimTarget) {
        double baseAngle = owner.tickCount * 0.12D;
        double radius = 1.2D;

        for (int i = 0; i < 3; i++) {
            double angle = baseAngle + (i * (Math.PI * 2.0D / 3.0D));
            double fx = owner.getX() + Math.cos(angle) * radius;
            double fy = owner.getY(0.85D) + 0.15D + Math.sin(owner.tickCount * 0.18D + i * 2.0D) * 0.14D;
            double fz = owner.getZ() + Math.sin(angle) * radius;

            Display.ItemDisplay display = state.getOrCreateDisplay(level, i, fx, fy, fz);
            if (display != null) {
                display.teleportTo(fx, fy, fz);

                float yawDeg;
                float pitchDeg = 0.0F;
                if (aimTarget != null) {
                    double dx = aimTarget.getX() - fx;
                    double dy = aimTarget.getEyeY() - fy;
                    double dz = aimTarget.getZ() - fz;
                    double horizDist = Math.sqrt(dx * dx + dz * dz);
                    yawDeg = (float) (-Mth.atan2(dx, dz) * Mth.RAD_TO_DEG);
                    pitchDeg = (float) (-Mth.atan2(dy, horizDist) * Mth.RAD_TO_DEG);
                } else {
                    yawDeg = (float) (-angle * Mth.RAD_TO_DEG) + 90.0F;
                }

                float scale = 0.65F;
                if (state.pulseTicks[i] > 0) {
                    scale += state.pulseTicks[i] * 0.06F;
                    state.pulseTicks[i]--;
                }

                Quaternionf rotation = new Quaternionf()
                        .rotateY((float) Math.toRadians(yawDeg))
                        .rotateX((float) Math.toRadians(pitchDeg));

                display.setTransformation(new Transformation(
                        new Vector3f(0.0F, 0.0F, 0.0F),
                        rotation,
                        new Vector3f(scale, scale, scale),
                        new Quaternionf()
                ));
            }

            // 魂エフェクト（魂の炎＋浮かび上がる魂）
            if ((owner.tickCount + i) % 3 == 0) {
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        fx, fy - 0.1D, fz,
                        1, 0.05D, 0.05D, 0.05D, 0.01D);
            }
            if ((owner.tickCount + i * 2) % 7 == 0) {
                level.sendParticles(ParticleTypes.SOUL,
                        fx, fy, fz,
                        1, 0.08D, 0.08D, 0.08D, 0.015D);
            }
        }
    }

    private LivingEntity findGazedTarget(LivingEntity viewer) {
        Vec3 eyePos = viewer.getEyePosition();
        Vec3 lookVec = viewer.getLookAngle();
        Vec3 endPos = eyePos.add(lookVec.scale(GAZE_RANGE));
        AABB searchBox = viewer.getBoundingBox().expandTowards(lookVec.scale(GAZE_RANGE)).inflate(1.2D);

        EntityHitResult hitResult = ProjectileUtil.getEntityHitResult(
                viewer,
                eyePos,
                endPos,
                searchBox,
                e -> e instanceof LivingEntity living
                        && living.isAlive()
                        && living != viewer
                        && viewer.canAttack(living)
                        && !viewer.isAlliedTo(living),
                GAZE_RANGE * GAZE_RANGE
        );

        if (hitResult != null && hitResult.getEntity() instanceof LivingEntity target) {
            return target;
        }
        return null;
    }

    private void fireFunnelSkull(ServerLevel level, LivingEntity owner, LivingEntity target, PossessionState state, int funnelIndex) {
        int idx = Mth.clamp(funnelIndex, 0, 2);
        state.pulseTicks[idx] = 5;

        double angle = (owner.tickCount * 0.12D) + (idx * (Math.PI * 2.0D / 3.0D));
        double radius = 1.2D;
        Vec3 spawnPos = new Vec3(
                owner.getX() + Math.cos(angle) * radius,
                owner.getY(0.85D) + 0.15D,
                owner.getZ() + Math.sin(angle) * radius
        );

        Vec3 targetAim = target.getEyePosition().subtract(0.0D, target.getBbHeight() * 0.25D, 0.0D);
        Vec3 direction = targetAim.subtract(spawnPos).normalize();

        WitherSkull skull = new WitherSkull(level, owner, direction.scale(0.28D));
        skull.setOwner(owner);
        skull.setPosRaw(spawnPos.x, spawnPos.y, spawnPos.z);
        level.addFreshEntity(skull);

//        target.hurt(owner.damageSources().indirectMagic(skull, owner), 4.0F);

        level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z,
                SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 0.85F, 1.15F + idx * 0.1F);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                spawnPos.x, spawnPos.y, spawnPos.z,
                10, 0.14D, 0.14D, 0.14D, 0.05D);
        level.sendParticles(ParticleTypes.SOUL,
                spawnPos.x, spawnPos.y, spawnPos.z,
                4, 0.15D, 0.15D, 0.15D, 0.03D);
    }

    private static class PossessionState {
        final UUID[] displayEntityUuids = new UUID[3];
        final int[] pulseTicks = new int[]{0, 0, 0};
        int gazingTargetId = -1;
        int gazeTicks = 0;
        int lockedTargetId = -1;
        int queuedShots = 0;
        int shotIndex = 0;
        int shotDelayTicks = 0;
        int cooldownTicks = 0;
        long lastSeenTick = 0L;

        Display.ItemDisplay getOrCreateDisplay(ServerLevel level, int index, double x, double y, double z) {
            UUID existingUuid = this.displayEntityUuids[index];
            if (existingUuid != null) {
                Entity entity = level.getEntity(existingUuid);
                if (entity instanceof Display.ItemDisplay existing && existing.isAlive()) {
                    return existing;
                }
            }

            Display.ItemDisplay display = EntityType.ITEM_DISPLAY.create(level);
            if (display == null) {
                return null;
            }
            display.setPos(x, y, z);
            display.setItemStack(new ItemStack(Items.WITHER_SKELETON_SKULL));
            display.setItemTransform(ItemDisplayContext.HEAD);
            display.setBillboardConstraints(Display.BillboardConstraints.FIXED);
            display.setPosRotInterpolationDuration(2);
            display.setViewRange(0.6F);
            display.setShadowRadius(0.0F);
            display.setShadowStrength(0.0F);
            display.setNoGravity(true);
            display.setInvulnerable(true);
            display.addTag(FUNNEL_TAG);

            // 先にUUIDを登録してからワールドに追加する（ENTITY_LOADイベントでの誤消去防止）
            this.displayEntityUuids[index] = display.getUUID();
            level.addFreshEntity(display);
            return display;
        }

        void discardDisplaysAcrossLevels(MinecraftServer server) {
            if (server == null) {
                return;
            }
            for (int i = 0; i < 3; i++) {
                UUID uuid = this.displayEntityUuids[i];
                if (uuid != null) {
                    for (ServerLevel lvl : server.getAllLevels()) {
                        Entity entity = lvl.getEntity(uuid);
                        if (entity != null) {
                            entity.discard();
                        }
                    }
                    this.displayEntityUuids[i] = null;
                }
            }
        }
    }
}