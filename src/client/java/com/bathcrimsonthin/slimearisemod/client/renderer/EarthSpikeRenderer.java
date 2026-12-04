package com.bathcrimsonthin.slimearisemod.client.renderer;

import com.bathcrimsonthin.slimearisemod.entity.EarthSpikeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;

public class EarthSpikeRenderer extends EntityRenderer<EarthSpikeEntity> {

    private final BlockRenderDispatcher blockRenderer;

    // バニラ pointed_dripstone_up_tip.png (16x16) と同じ4段のピクセル階段定義
    // { ピクセル左端X(0..16), ピクセル右端X(0..16), ピクセル下端Y(0..16), ピクセル上端Y(0..16) }
    private static final int[][] DRIPSTONE_PIXEL_RECTS = {
            {5, 11, 0, 5},   // 根元: 幅 6px, 高さ 5px
            {6, 10, 5, 10},  // 中下: 幅 4px, 高さ 5px
            {7, 9, 10, 14},  // 中上: 幅 2px, 高さ 4px
            {7, 8, 14, 16}   // 先端: 幅 1px, 高さ 2px
    };

    public EarthSpikeRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blockRenderer = context.getBlockRenderDispatcher();
    }

    @Override
    public void render(EarthSpikeEntity entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float extension = entity.getExtension();
        if (extension <= 0.01F) {
            return;
        }

        BlockState sourceState = entity.getSourceBlockState();
        TextureAtlasSprite sprite = this.blockRenderer.getBlockModel(sourceState).getParticleIcon();

        int tint = Minecraft.getInstance().getBlockColors().getColor(sourceState, entity.level(), entity.blockPosition(), 0);
        float r = (tint >= 0) ? ((tint >> 16) & 0xFF) / 255.0F : 1.0F;
        float g = (tint >= 0) ? ((tint >> 8) & 0xFF) / 255.0F : 1.0F;
        float b = (tint >= 0) ? (tint & 0xFF) / 255.0F : 1.0F;

        poseStack.pushPose();

        // トゲの突き出し方向へ回転
        Direction dir = entity.getSpikeDirection();
        switch (dir) {
            case DOWN -> {
                poseStack.translate(0.0D, 1.0D, 0.0D);
                poseStack.mulPose(Axis.XP.rotationDegrees(180.0F));
            }
            case NORTH -> {
                poseStack.translate(0.0D, 0.5D, 0.5D);
                poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            }
            case SOUTH -> {
                poseStack.translate(0.0D, 0.5D, -0.5D);
                poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            }
            case WEST -> {
                poseStack.translate(0.5D, 0.5D, 0.0D);
                poseStack.mulPose(Axis.ZP.rotationDegrees(90.0F));
            }
            case EAST -> {
                poseStack.translate(-0.5D, 0.5D, 0.0D);
                poseStack.mulPose(Axis.ZP.rotationDegrees(-90.0F));
            }
            default -> {
            }
        }

        // 地面からせり上がる動き（サイズ拡大ではなく下からスライドして生えることでドットの縦横比1:1を維持）
        float emergeOffset = (1.0F - extension) * -1.0F;
        poseStack.translate(0.0F, emergeOffset, 0.0F);

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));

        // 鍾乳石と同じく45度回転させた2枚の板をX字にクロス描画
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(45.0F));
        renderPixelDripstoneBlade(poseStack, consumer, sprite, packedLight, r, g, b);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-45.0F));
        renderPixelDripstoneBlade(poseStack, consumer, sprite, packedLight, r * 0.92F, g * 0.92F, b * 0.92F);
        poseStack.popPose();

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    /**
     * 16x16ピクセルグリッドに完全に沿った直角矩形の集合として鍾乳石シルエットを描画する
     */
    private static void renderPixelDripstoneBlade(PoseStack poseStack, VertexConsumer consumer, TextureAtlasSprite sprite,
                                                  int light, float r, float g, float b) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();

        float uMin = sprite.getU0();
        float uMax = sprite.getU1();
        float vMin = sprite.getV0();
        float vMax = sprite.getV1();

        for (int[] rect : DRIPSTONE_PIXEL_RECTS) {
            float px0 = rect[0] / 16.0F;
            float px1 = rect[1] / 16.0F;
            float py0 = rect[2] / 16.0F;
            float py1 = rect[3] / 16.0F;

            // ワールド座標（中心0基準で 1ブロック = 16px の等倍スケール）
            float x0 = px0 - 0.5F;
            float x1 = px1 - 0.5F;
            float y0 = py0;
            float y1 = py1;

            // テクスチャUVも16x16の同じピクセル位置を切り出す（テクスチャの歪みゼロ）
            float u0 = Mth.lerp(px0, uMin, uMax);
            float u1 = Mth.lerp(px1, uMin, uMax);
            float vBottom = Mth.lerp(1.0F - py0, vMin, vMax);
            float vTop = Mth.lerp(1.0F - py1, vMin, vMax);

            consumer.addVertex(mat, x0, y0, 0.0F)
                    .setColor(r, g, b, 1.0F).setUv(u0, vBottom).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 0.0F, 1.0F);
            consumer.addVertex(mat, x1, y0, 0.0F)
                    .setColor(r, g, b, 1.0F).setUv(u1, vBottom).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 0.0F, 1.0F);
            consumer.addVertex(mat, x1, y1, 0.0F)
                    .setColor(r, g, b, 1.0F).setUv(u1, vTop).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 0.0F, 1.0F);
            consumer.addVertex(mat, x0, y1, 0.0F)
                    .setColor(r, g, b, 1.0F).setUv(u0, vTop).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 0.0F, 1.0F);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(EarthSpikeEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}