package com.bathcrimsonthin.slimearisemod.client.renderer;

import com.bathcrimsonthin.slimearisemod.entity.ShockwaveBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

public class ShockwaveBlockRenderer extends EntityRenderer<ShockwaveBlockEntity> {

    private final BlockRenderDispatcher blockRenderer;

    public ShockwaveBlockRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blockRenderer = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(ShockwaveBlockEntity entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float lift = entity.getLiftHeight();
        if (lift <= 0.005F) {
            return;
        }

        BlockState state = entity.getBlockState();
        if (state.getRenderShape() != RenderShape.MODEL) {
            return;
        }

        Level level = entity.level();
        BlockPos blockPos = entity.blockPosition();

        poseStack.pushPose();
        // 元の地面ブロックの位置から lift 分だけ上に浮き上がらせる
        poseStack.translate(-0.5D, lift, -0.5D);

        var model = this.blockRenderer.getBlockModel(state);
        for (var renderType : net.minecraft.client.renderer.ItemBlockRenderTypes.getChunkRenderType(state) != null
                ? java.util.List.of(net.minecraft.client.renderer.ItemBlockRenderTypes.getChunkRenderType(state))
                : java.util.List.<net.minecraft.client.renderer.RenderType>of()) {
            this.blockRenderer.getModelRenderer().tesselateBlock(
                    level,
                    model,
                    state,
                    blockPos,
                    poseStack,
                    buffer.getBuffer(renderType),
                    false,
                    RandomSource.create(),
                    state.getSeed(blockPos),
                    OverlayTexture.NO_OVERLAY
            );
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(ShockwaveBlockEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}