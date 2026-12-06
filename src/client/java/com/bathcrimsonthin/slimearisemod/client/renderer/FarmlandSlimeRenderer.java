package com.bathcrimsonthin.slimearisemod.client.renderer;

import com.bathcrimsonthin.slimearisemod.entity.FarmlandSlimeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.SlimeModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.SlimeOuterLayer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;

public class FarmlandSlimeRenderer extends MobRenderer<FarmlandSlimeEntity, SlimeModel<FarmlandSlimeEntity>> {

    /** バニラのスライムテクスチャ（外皮・目・口をそのまま流用） */
    private static final ResourceLocation SLIME_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/slime/slime.png");

    private final BlockRenderDispatcher blockRenderer;

    public FarmlandSlimeRenderer(EntityRendererProvider.Context context) {
        super(context, new SlimeModel<>(context.bakeLayer(ModelLayers.SLIME)), 0.35F);
        this.blockRenderer = context.getBlockRenderDispatcher();

        // バニラ SlimeModel の内部キューブ("cube")を非表示にし、カスタムの「耕地＋ポテト作物コア」を描画する
        if (this.model.root().hasChild("cube")) {
            this.model.root().getChild("cube").visible = false;
        }

        // 1. 先に不透明/カットアウトの内部コア（耕地＋ポテト）を描画
        this.addLayer(new FarmlandAndPotatoCoreLayer(this));
        // 2. その後から半透明の外皮を描画
        this.addLayer(new SlimeOuterLayer<>(this, context.getModelSet()));
    }

    @Override
    public void render(FarmlandSlimeEntity slime, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        this.shadowRadius = 0.25F * (float) slime.getSize();
        super.render(slime, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    protected void scale(FarmlandSlimeEntity slime, PoseStack poseStack, float partialTickTime) {
        poseStack.scale(0.999F, 0.999F, 0.999F);
        poseStack.translate(0.0D, 0.001D, 0.0D);
        float size = (float) slime.getSize();
        float squish = Mth.lerp(partialTickTime, slime.oSquish, slime.squish) / (size * 0.5F + 1.0F);
        float invSquish = 1.0F / (squish + 1.0F);
        poseStack.scale(invSquish * size, 1.0F / invSquish * size, invSquish * size);
    }

    @Override
    public ResourceLocation getTextureLocation(FarmlandSlimeEntity entity) {
        return SLIME_TEXTURE;
    }

    /**
     * 内部コアとして「湿潤耕地ブロック（コアと同サイズ・同中心）」＋「成長段階に応じたポテト作物」を描画するレイヤー
     */
    private class FarmlandAndPotatoCoreLayer extends RenderLayer<FarmlandSlimeEntity, SlimeModel<FarmlandSlimeEntity>> {

        public FarmlandAndPotatoCoreLayer(FarmlandSlimeRenderer parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                           FarmlandSlimeEntity slime, float limbSwing, float limbSwingAmount,
                           float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
            int overlayCoords = LivingEntityRenderer.getOverlayCoords(
                    slime,
                    FarmlandSlimeRenderer.this.getWhiteOverlayProgress(slime, partialTicks)
            );

            BlockState farmlandState = Blocks.FARMLAND.defaultBlockState()
                    .setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE);
            BlockState potatoState = Blocks.POTATOES.defaultBlockState()
                    .setValue(CropBlock.AGE, slime.getPotatoAge());

            BakedModel farmlandModel = FarmlandSlimeRenderer.this.blockRenderer.getBlockModel(farmlandState);
            BakedModel potatoModel = FarmlandSlimeRenderer.this.blockRenderer.getBlockModel(potatoState);

            poseStack.pushPose();
            // バニラ SlimeModel の外皮中心 (Y = 20.0 / 16.0) に合わせ、上下の余白を完全に均等にする
            poseStack.translate(0.0D, 20.0D / 16.0D, 0.0D);
            // SlimeModel の上下反転座標系を正立させる
            poseStack.mulPose(Axis.XP.rotationDegrees(180.0F));

            // バニラ SlimeModel の内部コアと同じ大きさ (6/16 = 0.375)
            float coreScale = 6.0F / 16.0F;
            poseStack.scale(coreScale, coreScale, coreScale);

            var cutoutBuffer = buffer.getBuffer(RenderType.cutout());

            // 1. 湿潤耕地ブロック（中心をスライム中心と完全に一致させる）
            poseStack.pushPose();
            poseStack.translate(-0.5D, -0.5D, -0.5D);
            FarmlandSlimeRenderer.this.blockRenderer.getModelRenderer().renderModel(
                    poseStack.last(),
                    cutoutBuffer,
                    farmlandState,
                    farmlandModel,
                    1.0F, 1.0F, 1.0F,
                    packedLight,
                    overlayCoords
            );
            poseStack.popPose();

            // 2. 耕地の上面 (Y = -0.5 + 15/16) から生えるポテト作物
            poseStack.pushPose();
            poseStack.translate(-0.5D, -0.5D + (15.0D / 16.0D), -0.5D);
            FarmlandSlimeRenderer.this.blockRenderer.getModelRenderer().renderModel(
                    poseStack.last(),
                    cutoutBuffer,
                    potatoState,
                    potatoModel,
                    1.0F, 1.0F, 1.0F,
                    packedLight,
                    overlayCoords
            );
            poseStack.popPose();

            poseStack.popPose();
        }
    }
}