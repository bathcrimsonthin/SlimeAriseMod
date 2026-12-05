package com.bathcrimsonthin.slimearisemod.client.renderer;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import com.bathcrimsonthin.slimearisemod.entity.CloudSlimeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.SlimeModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.SlimeOuterLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

public class CloudSlimeRenderer extends MobRenderer<CloudSlimeEntity, SlimeModel<CloudSlimeEntity>> {

    private static final ResourceLocation SLIME_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "textures/entity/cloud_slime.png");

    private final ModelPart cloudCore;

    public CloudSlimeRenderer(EntityRendererProvider.Context context) {
        super(context, new SlimeModel<>(context.bakeLayer(ModelLayers.SLIME)), 0.45F);
        this.cloudCore = createCloudCoreModel();

        // RenderLayerとして登録することで、死亡時の横倒し回転やダメージ・死亡時の赤みエフェクトを本体と完全同期させる
        this.addLayer(new CloudCoreLayer(this));
        this.addLayer(new SlimeOuterLayer<>(this, context.getModelSet()));

        // バニラ SlimeModel に最初から入っている内部キューブ("cube")を非表示にし、
        // 目・口パーツとカスタム雲コア(cloudCore)だけが見えるようにする
        if (this.model.root().hasChild("cube")) {
            this.model.root().getChild("cube").visible = false;
        }
    }

    /**
     * 元のスライムテクスチャ(64x32)の内部コアUV(texOffs(0, 16), 6x6x6)を使う単一直方体モデル
     */
    private static ModelPart createCloudCoreModel() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // 6x6x6 ボックスを中心原点 (-3, -3, -3) に配置（16.0F = 1.0ブロックスケール基準で 0.375 ブロック幅）
        root.addOrReplaceChild("core",
                CubeListBuilder.create().texOffs(0, 16).addBox(-3.0F, -3.0F, -3.0F, 6.0F, 6.0F, 6.0F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 64, 32).bakeRoot();
    }

    @Override
    public void render(CloudSlimeEntity slime, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        this.shadowRadius = 0.45F * (float) slime.getSize();
        super.render(slime, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    protected void scale(CloudSlimeEntity slime, PoseStack poseStack, float partialTickTime) {
        poseStack.scale(0.999F, 0.999F, 0.999F);
        poseStack.translate(0.0D, 0.001D, 0.0D);
        float size = (float) slime.getSize();
        float squish = Mth.lerp(partialTickTime, slime.oSquish, slime.squish) / (size * 0.5F + 1.0F);
        float invSquish = 1.0F / (squish + 1.0F);

        // 雲が縮んでいる間は外皮も少ししぼむ（0.82倍〜1.0倍）
        float chargeScale = 0.82F + 0.18F * slime.getCloudCharge();

        // 横幅 2.2倍、高さ 0.62倍の幅広い雲スライム比率
        float widthScale = invSquish * size * 2.2F * chargeScale;
        float heightScale = (1.0F / invSquish) * size * 0.62F * chargeScale;
        poseStack.scale(widthScale, heightScale, widthScale);
    }

    @Override
    public ResourceLocation getTextureLocation(CloudSlimeEntity entity) {
        return SLIME_TEXTURE;
    }

    /**
     * 本体と同じ座標空間・死亡アニメーション・赤みオーバーレイを共有して内部の雲コアを描画するレイヤー
     */
    private class CloudCoreLayer extends RenderLayer<CloudSlimeEntity, SlimeModel<CloudSlimeEntity>> {

        public CloudCoreLayer(CloudSlimeRenderer parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                           CloudSlimeEntity slime, float limbSwing, float limbSwingAmount,
                           float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
            if (!slime.hasInnerCloud()) {
                return;
            }

            poseStack.pushPose();

            float charge = Mth.clamp(slime.getCloudCharge(), 0.0F, 1.0F);
            float chargeScale = 0.82F + 0.18F * charge;

            // SlimeModel 座標系（Y=24が地面・Y=20がスライム中心）に配置し、
            // 親側 scale() の chargeScale を打ち消した上で charge 倍率を適用する
            float coreRatio = charge / chargeScale;
            poseStack.translate(0.0D, 20.0D / 16.0D, 0.0D);
            poseStack.scale(coreRatio, coreRatio, coreRatio);

            // 降雨中は元のテクスチャに暗い雨雲グレー(65, 72, 85)を乗算、それ以外は元のテクスチャそのまま(255, 255, 255)
            int color = (slime.getCloudState() == CloudSlimeEntity.STATE_RAINING)
                    ? FastColor.ARGB32.color(255, 65, 72, 85)
                    : FastColor.ARGB32.color(255, 255, 255, 255);

            // ダメージ時・死亡時の赤み／白フラッシュオーバーレイ座標を取得
            int overlayCoords = LivingEntityRenderer.getOverlayCoords(
                    slime,
                    CloudSlimeRenderer.this.getWhiteOverlayProgress(slime, partialTicks)
            );

            VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(SLIME_TEXTURE));
            CloudSlimeRenderer.this.cloudCore.render(poseStack, consumer, packedLight, overlayCoords, color);

            poseStack.popPose();
        }
    }
}