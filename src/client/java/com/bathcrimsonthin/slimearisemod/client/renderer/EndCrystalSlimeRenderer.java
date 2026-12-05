package com.bathcrimsonthin.slimearisemod.client.renderer;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import com.bathcrimsonthin.slimearisemod.entity.EndCrystalSlimeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.SlimeModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.SlimeOuterLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class EndCrystalSlimeRenderer extends MobRenderer<EndCrystalSlimeEntity, SlimeModel<EndCrystalSlimeEntity>> {

    /**
     * 自作テクスチャ (64x32):
     * - (0, 0)-(32, 16) : クリアな外皮
     * - (32, 0)-(40, 8) : 発光する目・口
     * - (0, 16)-(24, 32): コア部分に描いた鉄格子
     */
    private static final ResourceLocation SLIME_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "textures/entity/end_crystal_slime.png");

    /** バニラのエンドクリスタルテクスチャ (64x32) */
    private static final ResourceLocation END_CRYSTAL_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/end_crystal/end_crystal.png");

    private static final float SIN_45 = (float) Math.sin(Math.PI / 4.0D);

    private final ModelPart customIronCageCore;
    private final ModelPart crystalGlass;
    private final ModelPart crystalCore;

    public EndCrystalSlimeRenderer(EntityRendererProvider.Context context) {
        super(context, new SlimeModel<>(context.bakeLayer(ModelLayers.SLIME)), 0.35F);

        this.customIronCageCore = createCustomIronCageCoreModel();
        this.crystalGlass = createCrystalGlassModel();
        this.crystalCore = createCrystalCoreModel();

        this.addLayer(new InnerEndCrystalLayer(this));
        this.addLayer(new GlowingEyesLayer(this, context));
        this.addLayer(new SlimeOuterLayer<>(this, context.getModelSet()));
    }

    private static ModelPart createCustomIronCageCoreModel() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("cube",
                CubeListBuilder.create()
                        .texOffs(0, 16)
                        .addBox(-3.0F, -3.0F, -3.0F, 6.0F, 6.0F, 6.0F),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32).bakeRoot();
    }

    private static ModelPart createCrystalGlassModel() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("glass",
                CubeListBuilder.create()
                        .texOffs(0, 0)
                        .addBox(-4.0F, -4.0F, -4.0F, 8.0F, 8.0F, 8.0F),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32).bakeRoot();
    }

    private static ModelPart createCrystalCoreModel() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("core",
                CubeListBuilder.create()
                        .texOffs(32, 0)
                        .addBox(-4.0F, -4.0F, -4.0F, 8.0F, 8.0F, 8.0F),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32).bakeRoot();
    }

    @Override
    public void render(EndCrystalSlimeEntity slime, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        this.shadowRadius = 0.25F * (float) slime.getSize();
        super.render(slime, entityYaw, partialTicks, poseStack, buffer, packedLight);

        // 回復リンク対象がいる場合、スライムのコア中心から対象へ向かって回復ビームを描画
        int healTargetId = slime.getHealTargetEntityId();
        if (healTargetId != -1) {
            Entity target = slime.level().getEntity(healTargetId);
            if (target != null && target.isAlive()) {
                float slimeX = (float) Mth.lerp(partialTicks, slime.xo, slime.getX());
                float slimeY = (float) Mth.lerp(partialTicks, slime.yo, slime.getY());
                float slimeZ = (float) Mth.lerp(partialTicks, slime.zo, slime.getZ());

                float targetX = (float) Mth.lerp(partialTicks, target.xo, target.getX());
                float targetY = (float) Mth.lerp(partialTicks, target.yo, target.getY());
                float targetZ = (float) Mth.lerp(partialTicks, target.zo, target.getZ());

                // 始点（スライム中心）から終点（対象中心）への差分ベクトル
                float dx = targetX - slimeX;
                float dy = (targetY + target.getBbHeight() * 0.5F) - (slimeY + slime.getBbHeight() * 0.5F);
                float dz = targetZ - slimeZ;

                // サイズに応じたビーム太さ倍率（size=2 -> 0.45倍, size=4 -> 0.85倍）
                float beamThickness = Mth.clamp(0.05F + slime.getSize() * 0.20F, 0.30F, 1.35F);

                poseStack.pushPose();
                // スライム中心位置へ移動
                poseStack.translate(0.0D, slime.getBbHeight() * 0.5F, 0.0D);

                // ビーム進行方向を軸に、垂直方向（太さ）だけを beamThickness 倍にスケーリング
                applyDirectionalThicknessScale(poseStack, dx, dy, dz, beamThickness);

                // EnderDragonRenderer.renderCrystalBeams は内部で Y+2.0F 分だけ上へずらして描画するため、
                // その分を差し引いてスライムのコア中心から正確に出るように補正する
                poseStack.translate(0.0D, -2.0D, 0.0D);

                EnderDragonRenderer.renderCrystalBeams(
                        dx, dy, dz,
                        partialTicks,
                        slime.tickCount,
                        poseStack,
                        buffer,
                        packedLight
                );
                poseStack.popPose();
            }
        }
    }

    /**
     * (dx, dy, dz) 方向の長さは変えず、ビームの断面の太さだけを thickness 倍にする行列変換
     */
    private static void applyDirectionalThicknessScale(PoseStack poseStack, float dx, float dy, float dz, float thickness) {
        Vector3f dir = new Vector3f(dx, dy, dz);
        if (dir.lengthSquared() < 1.0E-6F || Math.abs(thickness - 1.0F) < 1.0E-3F) {
            return;
        }
        dir.normalize();

        // 進行方向 dir を +Y 軸に揃える回転を求め、XZ（太さ方向）だけスケーリングしてから元の向きへ戻す
        Quaternionf toUp = new Quaternionf().rotationTo(dir, new Vector3f(0.0F, 1.0F, 0.0F));
        Quaternionf fromUp = new Quaternionf(toUp).conjugate();

        Matrix4f transform = new Matrix4f()
                .rotate(fromUp)
                .scale(thickness, 1.0F, thickness)
                .rotate(toUp);

        poseStack.mulPose(transform);
    }

    @Override
    protected void scale(EndCrystalSlimeEntity slime, PoseStack poseStack, float partialTickTime) {
        poseStack.scale(0.999F, 0.999F, 0.999F);
        poseStack.translate(0.0D, 0.001D, 0.0D);
        float size = (float) slime.getSize();
        float squish = Mth.lerp(partialTickTime, slime.oSquish, slime.squish) / (size * 0.5F + 1.0F);
        float invSquish = 1.0F / (squish + 1.0F);
        poseStack.scale(invSquish * size, 1.0F / invSquish * size, invSquish * size);
    }

    @Override
    public ResourceLocation getTextureLocation(EndCrystalSlimeEntity entity) {
        return SLIME_TEXTURE;
    }

    /**
     * 鉄格子コアの内部で回転・浮遊するエンドクリスタルと、自作鉄格子コアの裏面まで透ける描画レイヤー
     */
    private class InnerEndCrystalLayer extends RenderLayer<EndCrystalSlimeEntity, SlimeModel<EndCrystalSlimeEntity>> {

        public InnerEndCrystalLayer(EndCrystalSlimeRenderer parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                           EndCrystalSlimeEntity slime, float limbSwing, float limbSwingAmount,
                           float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
            int overlayCoords = LivingEntityRenderer.getOverlayCoords(
                    slime,
                    EndCrystalSlimeRenderer.this.getWhiteOverlayProgress(slime, partialTicks)
            );

            // スライム中心位置 (SlimeModel 座標系 Y = 20/16)
            poseStack.pushPose();
            poseStack.translate(0.0D, 20.0D / 16.0D, 0.0D);

            // 1. 鉄格子コアの中に収まるサイズ(0.42倍)で回転するエンドクリスタル
            poseStack.pushPose();
            float floatBob = Mth.sin(ageInTicks * 0.12F) * 0.03F;
            poseStack.translate(0.0D, floatBob, 0.0D);
            poseStack.scale(0.42F, 0.42F, 0.42F);

            float spinAngle = ageInTicks * 3.0F;
            VertexConsumer crystalConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(END_CRYSTAL_TEXTURE));

            // 外側ガラス枠 1
            poseStack.mulPose(Axis.YP.rotationDegrees(spinAngle));
            poseStack.mulPose(new Quaternionf().setAngleAxis((float) (Math.PI / 3.0D), SIN_45, 0.0F, SIN_45));
            EndCrystalSlimeRenderer.this.crystalGlass.render(poseStack, crystalConsumer, LightTexture.FULL_BRIGHT, overlayCoords);

            // 内側ガラス枠 2（逆向き斜め回転）
            poseStack.scale(0.875F, 0.875F, 0.875F);
            poseStack.mulPose(new Quaternionf().setAngleAxis((float) (Math.PI / 3.0D), SIN_45, 0.0F, SIN_45));
            poseStack.mulPose(Axis.YP.rotationDegrees(spinAngle));
            EndCrystalSlimeRenderer.this.crystalGlass.render(poseStack, crystalConsumer, LightTexture.FULL_BRIGHT, overlayCoords);

            // 中心のピンククリスタルコア
            poseStack.scale(0.875F, 0.875F, 0.875F);
            poseStack.mulPose(new Quaternionf().setAngleAxis((float) (Math.PI / 3.0D), SIN_45, 0.0F, SIN_45));
            poseStack.mulPose(Axis.YP.rotationDegrees(spinAngle));
            EndCrystalSlimeRenderer.this.crystalCore.render(poseStack, crystalConsumer, LightTexture.FULL_BRIGHT, overlayCoords);
            poseStack.popPose();

            // 2. 自作テクスチャの鉄格子コアを entityCutoutNoCull（両面描画・透過くり抜き）で重ねる
            VertexConsumer cageConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(SLIME_TEXTURE));
            EndCrystalSlimeRenderer.this.customIronCageCore.render(poseStack, cageConsumer, packedLight, overlayCoords);

            poseStack.popPose();
        }
    }

    /**
     * 目・口をフルブライト発光させるレイヤー
     */
    private class GlowingEyesLayer extends RenderLayer<EndCrystalSlimeEntity, SlimeModel<EndCrystalSlimeEntity>> {

        private final SlimeModel<EndCrystalSlimeEntity> eyesModel;

        public GlowingEyesLayer(EndCrystalSlimeRenderer parent, EntityRendererProvider.Context context) {
            super(parent);
            this.eyesModel = new SlimeModel<>(context.bakeLayer(ModelLayers.SLIME));
            if (this.eyesModel.root().hasChild("cube")) {
                this.eyesModel.root().getChild("cube").visible = false;
            }
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                           EndCrystalSlimeEntity slime, float limbSwing, float limbSwingAmount,
                           float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
            int overlayCoords = LivingEntityRenderer.getOverlayCoords(
                    slime,
                    EndCrystalSlimeRenderer.this.getWhiteOverlayProgress(slime, partialTicks)
            );
            this.getParentModel().copyPropertiesTo(this.eyesModel);
            this.eyesModel.setupAnim(slime, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);

            VertexConsumer eyesConsumer = buffer.getBuffer(RenderType.eyes(SLIME_TEXTURE));
            this.eyesModel.renderToBuffer(poseStack, eyesConsumer, LightTexture.FULL_BRIGHT, overlayCoords);
        }
    }
}