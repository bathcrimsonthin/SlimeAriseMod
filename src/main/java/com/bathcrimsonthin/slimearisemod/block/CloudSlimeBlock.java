package com.bathcrimsonthin.slimearisemod.block;

import com.bathcrimsonthin.slimearisemod.entity.RisingCloudSlimeEntity;
import com.bathcrimsonthin.slimearisemod.entity.SlimeRainHelper;
import com.bathcrimsonthin.slimearisemod.particle.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlimeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

public class CloudSlimeBlock extends SlimeBlock {

    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public CloudSlimeBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean hasSignal = context.getLevel().hasNeighborSignal(context.getClickedPos());
        return this.defaultBlockState().setValue(POWERED, hasSignal);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!oldState.is(state.getBlock())) {
            level.scheduleTick(pos, this, 2);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        level.scheduleTick(pos, this, 2);
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
                                   BlockPos neighborPos, boolean movedByPiston) {
        if (!level.isClientSide) {
            boolean powered = level.hasNeighborSignal(pos);
            if (state.getValue(POWERED) != powered) {
                level.setBlock(pos, state.setValue(POWERED, powered), 3);
            }
            level.scheduleTick(pos, this, 2);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // 1. 上にブロックがない（空気・水・草などの置換可能空間）場合は、砂利と逆に上空へ浮上する
        if (canRiseThrough(level, pos.above()) && pos.getY() < level.getMaxBuildHeight() - 1) {
            RisingCloudSlimeEntity risingEntity = RisingCloudSlimeEntity.riseFromBlock(level, pos, state);
            if (risingEntity != null) {
                return;
            }
        }

        // 2. レッドストーン信号がONの間はスライム雨を降らせ続ける
        if (state.getValue(POWERED)) {
            performBlockSlimeRain(level, pos);
            level.scheduleTick(pos, this, 2);
        }
    }

    /**
     * 真上のブロックをすり抜けて上昇できるか判定（砂利の FallingBlock.isFree と逆方向の判定）
     */
    public static boolean canRiseThrough(Level level, BlockPos abovePos) {
        if (abovePos.getY() >= level.getMaxBuildHeight()) {
            return false;
        }
        BlockState aboveState = level.getBlockState(abovePos);
        return aboveState.isAir() || aboveState.canBeReplaced();
    }

    private void performBlockSlimeRain(ServerLevel level, BlockPos pos) {
        int maxDrop = 10;
        int actualBottomY = pos.getY() - maxDrop;

        // 途中に固体ブロックがあればそこで雨が止まる
        for (int dy = 1; dy <= maxDrop; dy++) {
            BlockPos checkPos = pos.below(dy);
            if (level.getBlockState(checkPos).isSolidRender(level, checkPos)) {
                actualBottomY = checkPos.getY() + 1;
                break;
            }
        }

        int dropHeight = pos.getY() - actualBottomY;
        for (int i = 0; i < 3; i++) {
            double rx = pos.getX() + 0.08D + level.random.nextDouble() * 0.84D;
            double rz = pos.getZ() + 0.08D + level.random.nextDouble() * 0.84D;
            double ry = pos.getY() - 0.05D;
            level.sendParticles(ModParticles.SLIME_RAIN, rx, ry, rz, 1, 0.0D, 0.0D, 0.0D, 0.0D);

            if (dropHeight > 4) {
                level.sendParticles(ModParticles.SLIME_RAIN, rx, ry - 4.0D, rz, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }

        // 2 tick周期で呼ばれるため、0 または 1 のどちらかで確実に10 tickに1回判定を実行する
        long mod10 = level.getGameTime() % 10;
        if (level.getGameTime() % 30 < 2) {
            level.playSound(null, pos, SoundEvents.WEATHER_RAIN, SoundSource.BLOCKS, 0.35F, 1.3F);
        }

        if (mod10 < 2) {
            AABB rainBox = new AABB(
                    pos.getX(), actualBottomY, pos.getZ(),
                    pos.getX() + 1.0D, pos.getY(), pos.getZ() + 1.0D
            );
            boolean applyDamage = (level.getGameTime() % 20 < 2);
            SlimeRainHelper.applyRainEffectsToEntities(
                    level, rainBox, null, 1,
                    0.0F,
                    4.0F,
                    applyDamage
            );

            SlimeRainHelper.boostCropGrowthUnderRain(level, pos, maxDrop);
        }
    }
}