package com.bathcrimsonthin.slimearisemod.client.renderer;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import com.bathcrimsonthin.slimearisemod.entity.MoonSlimeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.SlimeModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.SlimeOuterLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

public class MoonSlimeRenderer extends MobRenderer<MoonSlimeEntity, SlimeModel<MoonSlimeEntity>> {

    private static final ResourceLocation SLIME_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "textures/entity/moon_slime.png");
    private static final ResourceLocation MOON_PHASES_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/environment/moon_phases.png");

    public MoonSlimeRenderer(EntityRendererProvider.Context context) {
        // ベースモデルは SlimeOuterLayer 等との互換のためそのまま渡すが、
        // getRenderType で描画を止めるため、地球コアは絶対に描画されない
        super(context, new SlimeModel<>(context.bakeLayer(ModelLayers.SLIME)), 0.25F);

        ModelPart innerRoot = context.bakeLayer(ModelLayers.SLIME);
        ModelPart rightEye = innerRoot.getChild("right_eye");
        ModelPart leftEye = innerRoot.getChild("left_eye");
        ModelPart mouth = innerRoot.getChild("mouth");

        // 1. 内部コア（現在の月齢の3Dキューブ）＋ 完全発光
        this.addLayer(new MoonCoreLayer(this));

        // 2. 目と口だけを描画＋発光させるレイヤー（EarthSlime と同じ RenderType.eyes）
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, MoonSlimeEntity entity,
                               float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
                if (entity.isInvisible()) {
                    return;
                }
                int overlay = getOverlayCoords(entity, 0.0F);

                // 通常描画
                VertexConsumer base = buffer.getBuffer(RenderType.entityCutoutNoCull(SLIME_TEXTURE));
                rightEye.render(poseStack, base, packedLight, overlay);
                leftEye.render(poseStack, base, packedLight, overlay);
                mouth.render(poseStack, base, packedLight, overlay);

                // 発光描画（EarthSlime と同じ方式）
                VertexConsumer glow = buffer.getBuffer(RenderType.eyes(SLIME_TEXTURE));
                rightEye.render(poseStack, glow, LightTexture.FULL_BRIGHT, overlay);
                leftEye.render(poseStack, glow, LightTexture.FULL_BRIGHT, overlay);
                mouth.render(poseStack, glow, LightTexture.FULL_BRIGHT, overlay);
            }
        });

        // 3. 外側の半透明ゼリーシェル（EarthSlimeRenderer と全く同じ標準の SlimeOuterLayer）
        this.addLayer(new SlimeOuterLayer<>(this, context.getModelSet()));
    }

    @Override
    protected RenderType getRenderType(MoonSlimeEntity entity, boolean bodyVisible, boolean translucent, boolean glowing) {
        // ベースモデル（moon_slime.png の地球コアを含む）の描画を完全に無効化する
        return null;
    }

    @Override
    public void render(MoonSlimeEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        this.shadowRadius = 0.25F * (float) entity.getSize();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    protected void scale(MoonSlimeEntity entity, PoseStack poseStack, float partialTickTime) {
        float scaleFactor = 0.999F;
        poseStack.scale(scaleFactor, scaleFactor, scaleFactor);
        poseStack.translate(0.0F, 0.001F, 0.0F);
        float size = (float) entity.getSize();
        float squish = Mth.lerp(partialTickTime, entity.oSquish, entity.squish) / (size * 0.5F + 1.0F);
        float invSquish = 1.0F / (squish + 1.0F);
        poseStack.scale(invSquish * size, 1.0F / invSquish * size, invSquish * size);
    }

    @Override
    public ResourceLocation getTextureLocation(MoonSlimeEntity entity) {
        return SLIME_TEXTURE;
    }

    /**
     * 前面（-Z）に月のテクスチャ（8x8）を貼り、後ろ（+Z）へ引き延ばした3D月コア
     */
    private static class MoonCoreLayer extends RenderLayer<MoonSlimeEntity, SlimeModel<MoonSlimeEntity>> {

        public MoonCoreLayer(RenderLayerParent<MoonSlimeEntity, SlimeModel<MoonSlimeEntity>> renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                           MoonSlimeEntity entity, float limbSwing, float limbSwingAmount,
                           float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
            if (entity.isInvisible()) {
                return;
            }

            int phase = entity.level().getMoonPhase();
            int uIdx = phase % 4;
            int vIdx = (phase / 4) % 2;

            float texW = 128.0F;
            float texH = 64.0F;
            float cellX = uIdx * 32.0F + 12.0F;
            float cellY = vIdx * 32.0F + 12.0F;

            float u0 = cellX / texW;
            float v0 = cellY / texH;
            float u1 = (cellX + 8.0F) / texW;
            float v1 = (cellY + 8.0F) / texH;

            float uLeftEdge1  = (cellX + 1.0F) / texW;
            float uRightEdge0 = (cellX + 7.0F) / texW;
            float vTopEdge1   = (cellY + 1.0F) / texH;
            float vBotEdge0   = (cellY + 7.0F) / texH;

            float half = 3.0F / 16.0F; // 0.1875F（6x6x6px、元のコアと完全一致）
            float centerY = 1.25F;
            int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);

            poseStack.pushPose();
            poseStack.translate(0.0F, centerY, 0.0F);
            Matrix4f pose = poseStack.last().pose();

            // 1パス＋FULL_BRIGHT で描画し、同座標での二重描画によるちらつきを完全に防ぐ
            VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(MOON_PHASES_TEXTURE));
            drawExtrudedMoonCube(pose, consumer, half, u0, v0, u1, v1, uLeftEdge1, uRightEdge0, vTopEdge1, vBotEdge0, LightTexture.FULL_BRIGHT, overlay);

            poseStack.popPose();
        }

        private static void drawExtrudedMoonCube(Matrix4f pose, VertexConsumer consumer, float half,
                                                 float u0, float v0, float u1, float v1,
                                                 float uLeftEdge1, float uRightEdge0,
                                                 float vTopEdge1, float vBotEdge0,
                                                 int light, int overlay) {
            // 正面 (-Z): 目と口がある側
            addQuad(pose, consumer,
                    -half, -half, -half,
                    half, -half, -half,
                    half,  half, -half,
                    -half,  half, -half,
                    u0, v0, u1, v1, 0, 0, -1, light, overlay);

            // 背面 (+Z)
            addQuad(pose, consumer,
                    half, -half,  half,
                    -half, -half,  half,
                    -half,  half,  half,
                    half,  half,  half,
                    u1, v0, u0, v1, 0, 0, 1, light, overlay);

            // 左側面 (-X)
            addQuad(pose, consumer,
                    -half, -half,  half,
                    -half, -half, -half,
                    -half,  half, -half,
                    -half,  half,  half,
                    uLeftEdge1, v0, u0, v1, -1, 0, 0, light, overlay);

            // 右側面 (+X)
            addQuad(pose, consumer,
                    half, -half, -half,
                    half, -half,  half,
                    half,  half,  half,
                    half,  half, -half,
                    u1, v0, uRightEdge0, v1, 1, 0, 0, light, overlay);

            // 上面 (-Y)
            addQuad(pose, consumer,
                    -half, -half,  half,
                    half, -half,  half,
                    half, -half, -half,
                    -half, -half, -half,
                    u0, vTopEdge1, u1, v0, 0, -1, 0, light, overlay);

            // 下面 (+Y)
            addQuad(pose, consumer,
                    -half,  half, -half,
                    half,  half, -half,
                    half,  half,  half,
                    -half,  half,  half,
                    u0, v1, u1, vBotEdge0, 0, 1, 0, light, overlay);
        }
    }

    private static void addQuad(Matrix4f pose, VertexConsumer consumer,
                                float x0, float y0, float z0,
                                float x1, float y1, float z1,
                                float x2, float y2, float z2,
                                float x3, float y3, float z3,
                                float u0, float v0, float u1, float v1,
                                float nx, float ny, float nz,
                                int light, int overlay) {
        consumer.addVertex(pose, x0, y0, z0).setColor(255, 255, 255, 255).setUv(u0, v0)
                .setOverlay(overlay).setLight(light).setNormal(nx, ny, nz);
        consumer.addVertex(pose, x1, y1, z1).setColor(255, 255, 255, 255).setUv(u1, v0)
                .setOverlay(overlay).setLight(light).setNormal(nx, ny, nz);
        consumer.addVertex(pose, x2, y2, z2).setColor(255, 255, 255, 255).setUv(u1, v1)
                .setOverlay(overlay).setLight(light).setNormal(nx, ny, nz);
        consumer.addVertex(pose, x3, y3, z3).setColor(255, 255, 255, 255).setUv(u0, v1)
                .setOverlay(overlay).setLight(light).setNormal(nx, ny, nz);
    }
}