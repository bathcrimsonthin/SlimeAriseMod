package com.bathcrimsonthin.slimearisemod.entity;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import com.bathcrimsonthin.slimearisemod.config.SlimeAriseConfig;
import com.bathcrimsonthin.slimearisemod.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class EarthSlimeEntity extends Slime {

    private static final EntityDataAccessor<Long> DATA_OVERWORLD_DAY_TIME =
            SynchedEntityData.defineId(EarthSlimeEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DATA_OVERWORLD_WEATHER =
            SynchedEntityData.defineId(EarthSlimeEntity.class, EntityDataSerializers.INT);

    // 自Mod用データパック拡張タグ（JSONで個別追加・除外も可能）
    private static final TagKey<Block> TAG_CUSTOM_SOFT =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "earth_slime_soft_blocks"));
    private static final TagKey<Block> TAG_CUSTOM_HARD =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "earth_slime_hard_blocks"));
    private static final TagKey<Block> TAG_CUSTOM_BLACKLIST =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "earth_slime_artificial_blacklist"));

    // Fabric / NeoForge 共通規約タグ (c:*)
    private static final TagKey<Block> C_STONES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "stones"));
    private static final TagKey<Block> C_ORES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "ores"));
    private static final TagKey<Block> C_OBSIDIANS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "obsidians"));
    private static final TagKey<Block> C_SANDS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "sands"));
    private static final TagKey<Block> C_GRAVELS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "gravels"));
    private static final TagKey<Block> C_CONCRETES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "concretes"));
    private static final TagKey<Block> C_GLASS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "glass_blocks"));
    private static final TagKey<Block> C_BRICKS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "bricks"));

    private boolean wasOnGround = false;
    private int specialAttackCooldown = 35;

    public EarthSlimeEntity(EntityType<? extends Slime> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.28D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_OVERWORLD_DAY_TIME, 0L);
        builder.define(DATA_OVERWORLD_WEATHER, 0);
    }

    @Override
    public void setSize(int size, boolean resetHealth) {
        super.setSize(size, resetHealth);
        double maxHealth = (double) (size * size * 5);
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealth);
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue((double) (size * 2));
        if (resetHealth) {
            this.setHealth((float) maxHealth);
        }
    }

    public long getSyncedOverworldDayTime() {
        return this.entityData.get(DATA_OVERWORLD_DAY_TIME);
    }

    public int getSyncedOverworldWeather() {
        return this.entityData.get(DATA_OVERWORLD_WEATHER);
    }

    private enum AttackChoice {
        SHOCKWAVE,
        CRUST_SPIKES,
        LIQUID_ORB
    }

    private record HardBlockAnchor(BlockPos spawnPos, Direction spikeDirection, BlockState blockState) {
    }

    private record LiquidSourceAnchor(BlockPos liquidPos, boolean isLava) {
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            // 1. オーバーワールドの昼夜・天候と常に同期
            ServerLevel overworld = serverLevel.getServer().overworld();
            this.entityData.set(DATA_OVERWORLD_DAY_TIME, overworld.getDayTime());
            int weather = overworld.isThundering() ? 2 : (overworld.isRaining() ? 1 : 0);
            this.entityData.set(DATA_OVERWORLD_WEATHER, weather);

            boolean justLanded = !this.wasOnGround && this.onGround();
            this.wasOnGround = this.onGround();

            if (this.specialAttackCooldown > 0) {
                this.specialAttackCooldown--;
            }

            // 2. 条件を満たす攻撃候補の中からランダムに1つ選択して実行
            boolean allowEnvAttacks = SlimeAriseConfig.get().behavior.allowEarthSlimeEnvironmentAttacks;
            LivingEntity target = this.getTarget();
            boolean hasValidTarget = target != null
                    && target.isAlive()
                    && !this.isTiny()
                    && !AlliedSlimeHelper.shouldProtectTarget(this, target)
                    && this.distanceToSqr(target) <= 256.0D; // 16ブロック以内

            if (allowEnvAttacks && hasValidTarget && (this.specialAttackCooldown <= 0 || justLanded)) {
                this.tryExecuteAvailableAttack(serverLevel, target, justLanded);
            }
        } else if (this.level().isClientSide) {
            if (this.random.nextInt(3) == 0) {
                this.level().addParticle(
                        ParticleTypes.END_ROD,
                        this.getRandomX(0.45D),
                        this.getRandomY(),
                        this.getRandomZ(0.45D),
                        0.0D, 0.01D, 0.0D
                );
            }
            int weather = this.getSyncedOverworldWeather();
            if (weather >= 1 && this.random.nextInt(4) == 0) {
                this.level().addParticle(
                        ParticleTypes.FALLING_WATER,
                        this.getRandomX(0.25D),
                        this.getY(0.55D),
                        this.getRandomZ(0.25D),
                        0.0D, -0.05D, 0.0D
                );
            }
            if (weather == 2 && this.random.nextInt(8) == 0) {
                this.level().addParticle(
                        ParticleTypes.ELECTRIC_SPARK,
                        this.getRandomX(0.3D),
                        this.getY(0.5D),
                        this.getRandomZ(0.3D),
                        (this.random.nextDouble() - 0.5D) * 0.1D,
                        (this.random.nextDouble() - 0.5D) * 0.1D,
                        (this.random.nextDouble() - 0.5D) * 0.1D
                );
            }
        }
    }

    /**
     * 3種の攻撃条件を判定し、満たしているものの中からランダムに1つ選んで実行する
     */
    private void tryExecuteAvailableAttack(ServerLevel level, LivingEntity target, boolean justLanded) {
        List<AttackChoice> availableChoices = new ArrayList<>();

        // 条件A: ショックウェーブ
        List<BlockPos> shockwaveBlocks = List.of();
        if (this.onGround() && this.isStandingOnSoftBlock(level)) {
            List<BlockPos> candidates = this.collectShockwaveBlocks(level);
            if (this.canShockwaveReachTarget(candidates, target)) {
                shockwaveBlocks = candidates;
                if (justLanded || this.specialAttackCooldown <= 0) {
                    availableChoices.add(AttackChoice.SHOCKWAVE);
                }
            }
        }

        // 条件B: トゲ攻撃（ターゲットの足元・壁・天井に固い自然ブロックがある）
        List<HardBlockAnchor> hardAnchors = (this.specialAttackCooldown <= 0)
                ? this.findHardBlockAnchorsAroundTarget(level, target)
                : List.of();
        if (!hardAnchors.isEmpty()) {
            availableChoices.add(AttackChoice.CRUST_SPIKES);
        }

        // 条件C: 水/溶岩オーブ（スライムの近くに水または溶岩の源/流がある）
        List<LiquidSourceAnchor> liquidAnchors = (this.specialAttackCooldown <= 0)
                ? this.findNearbyLiquids(level)
                : List.of();
        if (!liquidAnchors.isEmpty()) {
            availableChoices.add(AttackChoice.LIQUID_ORB);
        }

        if (availableChoices.isEmpty()) {
            return;
        }

        AttackChoice selected = availableChoices.get(this.random.nextInt(availableChoices.size()));
        switch (selected) {
            case SHOCKWAVE -> {
                this.triggerShockwave(level, shockwaveBlocks);
                this.specialAttackCooldown = 45 + this.random.nextInt(25);
            }
            case CRUST_SPIKES -> {
                this.performCrustSpikes(level, hardAnchors);
                this.specialAttackCooldown = 65 + this.random.nextInt(35);
            }
            case LIQUID_ORB -> {
                this.performLiquidOrbFromSource(level, target, liquidAnchors);
                this.specialAttackCooldown = 60 + this.random.nextInt(30);
            }
        }
    }

    // --- 自然ブロック・人工ブロック共通判定（バニラタグ ＋ c:* 共通タグ ＋ SoundType） ---

    private boolean isArtificialOrConstructedBlock(BlockState state) {
        if (state.is(TAG_CUSTOM_BLACKLIST)) {
            return true;
        }
        if (state.is(BlockTags.PLANKS)
                || state.is(BlockTags.STONE_BRICKS)
                || state.is(BlockTags.TERRACOTTA)
                || state.is(BlockTags.WOOL)
                || state.is(BlockTags.WOOL_CARPETS)
                || state.is(BlockTags.SLABS)
                || state.is(BlockTags.STAIRS)
                || state.is(BlockTags.WALLS)
                || state.is(BlockTags.FENCES)
                || state.is(BlockTags.FENCE_GATES)
                || state.is(BlockTags.DOORS)
                || state.is(BlockTags.TRAPDOORS)
                || state.is(BlockTags.LEAVES)
                || state.is(C_CONCRETES)
                || state.is(C_GLASS)
                || state.is(C_BRICKS)) {
            return true;
        }
        return state.is(Blocks.COBBLESTONE)
                || state.is(Blocks.COBBLED_DEEPSLATE)
                || state.is(Blocks.MOSSY_COBBLESTONE)
                || state.is(Blocks.BRICKS)
                || state.is(Blocks.NETHER_BRICKS)
                || state.is(Blocks.RED_NETHER_BRICKS)
                || state.is(Blocks.QUARTZ_BLOCK)
                || state.is(Blocks.SMOOTH_QUARTZ)
                || state.is(Blocks.PURPUR_BLOCK)
                || state.is(Blocks.PRISMARINE_BRICKS);
    }

    private boolean isSoftNaturalBlock(BlockState state) {
        if (state.is(TAG_CUSTOM_SOFT)) {
            return true;
        }
        if (this.isArtificialOrConstructedBlock(state)) {
            return false;
        }
        if (state.is(BlockTags.DIRT)
                || state.is(BlockTags.SAND)
                || state.is(BlockTags.SNOW)
                || state.is(C_SANDS)
                || state.is(C_GRAVELS)
                || state.is(Blocks.CLAY)
                || state.is(Blocks.GRAVEL)
                || state.is(Blocks.MOSS_BLOCK)
                || state.is(Blocks.MOSS_CARPET)
                || state.is(Blocks.SOUL_SAND)
                || state.is(Blocks.SOUL_SOIL)
                || state.is(Blocks.FARMLAND)
                || state.is(Blocks.MUD)) {
            return true;
        }
        SoundType sound = state.getSoundType();
        return state.is(BlockTags.MINEABLE_WITH_SHOVEL)
                && (sound == SoundType.GRASS
                || sound == SoundType.GRAVEL
                || sound == SoundType.SAND
                || sound == SoundType.MUD
                || sound == SoundType.SNOW
                || sound == SoundType.MOSS
                || sound == SoundType.SOUL_SAND
                || sound == SoundType.SOUL_SOIL);
    }

    private boolean isHardNaturalBlock(BlockState state) {
        if (state.is(TAG_CUSTOM_HARD)) {
            return true;
        }
        if (this.isArtificialOrConstructedBlock(state)) {
            return false;
        }
        if (state.getDestroySpeed(this.level(), BlockPos.ZERO) < 0.0F) {
            return false;
        }
        if (state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.BASE_STONE_NETHER)
                || state.is(BlockTags.LOGS)
                || state.is(C_STONES)
                || state.is(C_ORES)
                || state.is(C_OBSIDIANS)
                || state.is(BlockTags.COAL_ORES)
                || state.is(BlockTags.IRON_ORES)
                || state.is(BlockTags.COPPER_ORES)
                || state.is(BlockTags.GOLD_ORES)
                || state.is(BlockTags.REDSTONE_ORES)
                || state.is(BlockTags.LAPIS_ORES)
                || state.is(BlockTags.DIAMOND_ORES)
                || state.is(BlockTags.EMERALD_ORES)
                || state.is(Blocks.NETHER_QUARTZ_ORE)
                || state.is(Blocks.ANCIENT_DEBRIS)
                || state.is(Blocks.CALCITE)
                || state.is(Blocks.SMOOTH_BASALT)
                || state.is(Blocks.DRIPSTONE_BLOCK)
                || state.is(Blocks.OBSIDIAN)
                || state.is(Blocks.CRYING_OBSIDIAN)
                || state.is(Blocks.END_STONE)
                || state.is(Blocks.ICE)
                || state.is(Blocks.PACKED_ICE)
                || state.is(Blocks.BLUE_ICE)) {
            return true;
        }
        SoundType sound = state.getSoundType();
        return state.is(BlockTags.MINEABLE_WITH_PICKAXE)
                && (sound == SoundType.STONE
                || sound == SoundType.DEEPSLATE
                || sound == SoundType.TUFF
                || sound == SoundType.BASALT
                || sound == SoundType.NETHERRACK
                || sound == SoundType.CALCITE);
    }

    // --- 条件A判定＆実行: ショックウェーブ（柔らかい自然ブロックのみに波及） ---

    private boolean isStandingOnSoftBlock(ServerLevel level) {
        BlockPos below = BlockPos.containing(this.getX(), this.getY() - 0.1D, this.getZ());
        BlockState state = level.getBlockState(below);
        if (state.isAir()) {
            state = level.getBlockState(below.below());
        }
        return this.isSoftNaturalBlock(state);
    }

    private List<BlockPos> collectShockwaveBlocks(ServerLevel level) {
        int maxRadius = Math.min(3, 1 + this.getSize());
        BlockPos center = this.blockPosition();
        List<BlockPos> result = new ArrayList<>();

        for (int dx = -maxRadius; dx <= maxRadius; dx++) {
            for (int dz = -maxRadius; dz <= maxRadius; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist < 0.8D || dist > maxRadius + 0.3D) {
                    continue;
                }

                BlockPos groundPos = findSoftSurfaceBlock(level, center.offset(dx, 0, dz));
                if (groundPos != null) {
                    result.add(groundPos);
                }
            }
        }
        return result;
    }

    private boolean canShockwaveReachTarget(List<BlockPos> waveBlocks, LivingEntity target) {
        if (waveBlocks.isEmpty()) {
            return false;
        }

        double tx = target.getX();
        double ty = target.getY();
        double tz = target.getZ();

        for (BlockPos pos : waveBlocks) {
            double bx = pos.getX() + 0.5D;
            double surfaceY = pos.getY() + 1.0D;
            double bz = pos.getZ() + 0.5D;

            double horizDistSq = (tx - bx) * (tx - bx) + (tz - bz) * (tz - bz);
            double verticalDiff = Math.abs(ty - surfaceY);

            if (horizDistSq <= 1.32D && verticalDiff <= 1.2D) {
                return true;
            }
        }
        return false;
    }

    private void triggerShockwave(ServerLevel level, List<BlockPos> waveBlocks) {
        if (waveBlocks.isEmpty()) {
            return;
        }

        BlockPos center = this.blockPosition();
        this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.5F, 1.05F);

        float damage = 2.0F + this.getSize() * 1.5F;
        float knockback = 0.55F;
        float upwardLift = 0.42F + 0.08F * this.getSize();

        for (BlockPos groundPos : waveBlocks) {
            double dx = groundPos.getX() - center.getX();
            double dz = groundPos.getZ() - center.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);

            BlockState state = level.getBlockState(groundPos);
            int delayTicks = (int) Math.round((dist - 1.0D) * 3.0D);

            ShockwaveBlockEntity waveBlock = new ShockwaveBlockEntity(
                    level,
                    groundPos.getX() + 0.5D,
                    groundPos.getY(),
                    groundPos.getZ() + 0.5D,
                    state,
                    Math.max(0, delayTicks),
                    damage,
                    knockback,
                    upwardLift,
                    this
            );
            level.addFreshEntity(waveBlock);
        }
    }

    /**
     * 土の上に雪層(SNOW)や苔カーペット(MOSS_CARPET)等が乗っている場合は、
     * 下の土がそれらを突き抜けて浮き上がらないよう最表面のブロックを優先して取得する
     */
    @Nullable
    private BlockPos findSoftSurfaceBlock(ServerLevel level, BlockPos basePos) {
        for (int dy = 1; dy >= -2; dy--) {
            BlockPos check = basePos.above(dy);
            BlockState state = level.getBlockState(check);
            if (state.isAir() || !this.isSoftNaturalBlock(state)) {
                continue;
            }

            BlockState aboveState = level.getBlockState(check.above());
            // 上に雪や苔カーペット・その他ソフトブロックが乗っている場合は下の土を選ばずスキップする
            if (!aboveState.isAir()
                    && (aboveState.is(Blocks.SNOW)
                    || aboveState.is(Blocks.MOSS_CARPET)
                    || !aboveState.getCollisionShape(level, check.above()).isEmpty())) {
                continue;
            }

            // 通常のフルブロック、または雪層・苔カーペットなどの表面層なら採用
            if (state.isSolidRender(level, check) || state.is(Blocks.SNOW) || state.is(Blocks.MOSS_CARPET)) {
                return check;
            }
        }
        return null;
    }

    // --- 条件B判定＆実行: 固い自然ブロックからのトゲ攻撃 ---

    private List<HardBlockAnchor> findHardBlockAnchorsAroundTarget(ServerLevel level, LivingEntity target) {
        List<HardBlockAnchor> anchors = new ArrayList<>();
        BlockPos targetPos = target.blockPosition();

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos floorPos = targetPos.offset(dx, -1, dz);
                BlockPos abovePos = floorPos.above();
                BlockState floorState = level.getBlockState(floorPos);
                if (this.isHardNaturalBlock(floorState) && !level.getBlockState(abovePos).isSolidRender(level, abovePos)) {
                    anchors.add(new HardBlockAnchor(abovePos, Direction.UP, floorState));
                }
            }
        }

        for (Direction dir : Direction.values()) {
            if (dir == Direction.DOWN) continue;
            int maxDist = (dir == Direction.UP) ? 3 : 2;
            for (int d = 1; d <= maxDist; d++) {
                BlockPos wallPos = targetPos.relative(dir, d);
                BlockState wallState = level.getBlockState(wallPos);
                if (this.isHardNaturalBlock(wallState)) {
                    BlockPos openPos = wallPos.relative(dir.getOpposite());
                    if (!level.getBlockState(openPos).isSolidRender(level, openPos)) {
                        anchors.add(new HardBlockAnchor(openPos, dir.getOpposite(), wallState));
                    }
                    break;
                }
            }
        }

        return anchors;
    }

    private void performCrustSpikes(ServerLevel level, List<HardBlockAnchor> anchors) {
        List<HardBlockAnchor> pool = new ArrayList<>(anchors);
        int spawnCount = Math.min(pool.size(), 3 + this.getSize());

        for (int i = 0; i < spawnCount; i++) {
            HardBlockAnchor anchor = pool.remove(this.random.nextInt(pool.size()));
            BlockPos pos = anchor.spawnPos();
            double sx = pos.getX() + 0.5D;
            double sy = (anchor.spikeDirection() == Direction.UP) ? pos.getY() : pos.getY() + 0.15D;
            double sz = pos.getZ() + 0.5D;

            EarthSpikeEntity spike = new EarthSpikeEntity(
                    level,
                    sx, sy, sz,
                    anchor.spikeDirection(),
                    anchor.blockState(),
                    i * 3,
                    this
            );
            level.addFreshEntity(spike);
        }
    }

    // --- 条件C判定＆実行: 近くの水・溶岩からオーブを浮上させて発射 ---

    private List<LiquidSourceAnchor> findNearbyLiquids(ServerLevel level) {
        List<LiquidSourceAnchor> liquids = new ArrayList<>();
        BlockPos center = this.blockPosition();

        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-5, -2, -5), center.offset(5, 2, 5))) {
            FluidState fluid = level.getFluidState(pos);
            if (fluid.is(FluidTags.LAVA)) {
                liquids.add(new LiquidSourceAnchor(pos.immutable(), true));
            } else if (fluid.is(FluidTags.WATER)) {
                liquids.add(new LiquidSourceAnchor(pos.immutable(), false));
            }
        }
        return liquids;
    }

    private void performLiquidOrbFromSource(ServerLevel level, LivingEntity target, List<LiquidSourceAnchor> liquids) {
        LiquidSourceAnchor chosen = liquids.get(this.random.nextInt(liquids.size()));
        BlockPos pos = chosen.liquidPos();

        this.playSound(chosen.isLava() ? SoundEvents.BUCKET_FILL_LAVA : SoundEvents.BUCKET_FILL, 1.0F, 0.85F);

        LiquidOrbProjectile orb = new LiquidOrbProjectile(
                level,
                this,
                target,
                pos.getX() + 0.5D,
                pos.getY() + 0.4D,
                pos.getZ() + 0.5D,
                chosen.isLava()
        );
        level.addFreshEntity(orb);
    }

    // --- 飛翔体転移（Skyfall Link：地球コアとオーバーワールド上空が直結） ---

    public boolean tryAbsorbProjectile(Projectile projectile, @Nullable Entity attacker) {
        if (this.level().isClientSide
                || !(this.level() instanceof ServerLevel serverLevel)
                || !SlimeAriseConfig.get().behavior.allowEarthSlimeSkyfallLink) {
            return false;
        }
        if (!projectile.isAlive() || SkyfallLinkManager.isSkyfallProjectile(projectile)) {
            return false;
        }
        if (projectile.getOwner() == this) {
            return false;
        }

        Entity owner = (attacker != null) ? attacker : projectile.getOwner();
        this.absorbAndScheduleSkyfall(serverLevel, projectile, owner);
        this.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.4F);
        serverLevel.sendParticles(
                ParticleTypes.END_ROD,
                this.getX(), this.getY(0.5D), this.getZ(),
                14, 0.25D, 0.25D, 0.25D, 0.06D
        );
        serverLevel.sendParticles(
                ParticleTypes.GLOW,
                this.getX(), this.getY(0.5D), this.getZ(),
                10, 0.25D, 0.25D, 0.25D, 0.04D
        );
        projectile.discard();

        if (owner instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                && projectile instanceof net.minecraft.world.entity.projectile.AbstractArrow) {
            net.minecraft.advancements.AdvancementHolder adv = serverLevel.getServer().getAdvancements()
                    .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "spit_at_the_heavens"));
            if (adv != null) {
                serverPlayer.getAdvancements().award(adv, "shot_earth_slime");
            }
        }

        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity direct = source.getDirectEntity();
        if (direct instanceof Projectile projectile) {
            if (this.tryAbsorbProjectile(projectile, source.getEntity())) {
                return false;
            }
        }
        return super.hurt(source, amount);
    }

    private void absorbAndScheduleSkyfall(ServerLevel currentLevel, Projectile projectile, @Nullable Entity attacker) {
        CompoundTag savedNbt = new CompoundTag();
        if (!projectile.saveAsPassenger(savedNbt)) {
            return;
        }
        savedNbt.remove("inGround");
        savedNbt.remove("life");

        double originalSpeed = projectile.getDeltaMovement().length();
        ServerLevel overworld = currentLevel.getServer().overworld();
        boolean isOverworld = currentLevel.dimension() == Level.OVERWORLD;

        ServerLevel targetLevel;
        Entity dropTarget = null;
        Vec3 targetGroundPos;

        if (isOverworld) {
            targetLevel = currentLevel;
            dropTarget = (attacker != null && attacker.isAlive() && attacker.level() == currentLevel)
                    ? attacker
                    : this;
            targetGroundPos = dropTarget.position();
        } else {
            targetLevel = overworld;
            if (attacker != null && attacker.isAlive() && attacker.level() == overworld) {
                dropTarget = attacker;
                targetGroundPos = attacker.position();
            } else {
                double scale = DimensionType.getTeleportationScale(currentLevel.dimensionType(), overworld.dimensionType());
                targetGroundPos = new Vec3(this.getX() * scale, this.getY(), this.getZ() * scale);
            }
        }

        int delayTicks = SlimeAriseConfig.get().behavior.earthSlimeSkyfallDelayTicks;
        SkyfallLinkManager.schedule(targetLevel, targetGroundPos, dropTarget, savedNbt, originalSpeed, delayTicks);
    }

    @Override
    protected @NotNull ParticleOptions getParticleType() {
        return new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ModItems.EARTH_SLIME_BALL));
    }
}