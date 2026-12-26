package com.bathcrimsonthin.slimearisemod.client.renderer;

import com.bathcrimsonthin.slimearisemod.entity.MoonBeamEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class MoonBeamRenderer extends EntityRenderer<MoonBeamEntity> {

    private static final ResourceLocation BEAM_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/beacon_beam.png");

    public MoonBeamRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(MoonBeamEntity entity) {
        return BEAM_TEXTURE;
    }

    @Override
    public void render(MoonBeamEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        int age = entity.getBeamAge();
        float totalAge = age + partialTick;
        int telegraphTicks = entity.getTelegraphTicks();
        int totalTicks = entity.getTotalTicks();
        boolean isStrike = age >= telegraphTicks;

        // 空の月がある方向ベクトルを計算（MoonBeamEntity と同じ計算）
        float timeOfDay = entity.level().getTimeOfDay(partialTick);
        float angleRad = timeOfDay * ((float) Math.PI * 2.0F);
        float dirX = Mth.sin(angleRad);
        float dirY = Math.max(-Mth.cos(angleRad), 0.25F);
        float dirZ = 0.0F;
        Vector3f moonDir = new Vector3f(dirX, dirY, dirZ).normalize();

        poseStack.pushPose();
        // Y軸（上方向）を月の方向ベクトルに一致させる回転を適用
        Quaternionf rotation = new Quaternionf().rotationTo(new Vector3f(0.0F, 1.0F, 0.0F), moonDir);
        poseStack.mulPose(rotation);

        // ビーコンのようにゆっくり回転
        poseStack.mulPose(Axis.YP.rotationDegrees(totalAge * 10.0F));

        float length = 64.0F;
        float vScroll = -totalAge * (isStrike ? 0.12F : 0.04F);

        if (!isStrike) {
            // 予告フェーズ：細く淡い光の線
            float progress = Mth.clamp(totalAge / (float) telegraphTicks, 0.0F, 1.0F);
            float radius = Mth.lerp(progress, 0.03F, 0.08F);
            int alpha = (int) Mth.lerp(progress, 70.0F, 170.0F);
            renderBeamBox(poseStack, bufferSource, radius, length, vScroll, 190, 215, 255, alpha);
        } else {
            // 着弾フェーズ：芯（真っ白・不透明寄り）＋ 外側の光輪（淡い青銀・半透明）
            float strikeProgress = (totalAge - telegraphTicks) / (float) (totalTicks - telegraphTicks);
            float fade = 1.0F - Mth.clamp(strikeProgress, 0.0F, 1.0F);

            // 内側の芯
            renderBeamBox(poseStack, bufferSource, 0.22F * fade + 0.05F, length, vScroll,
                    245, 250, 255, (int) (240 * fade));
            // 外側のオーラ
            renderBeamBox(poseStack, bufferSource, 0.48F * fade + 0.12F, length, vScroll * 0.8F,
                    160, 200, 255, (int) (130 * fade));
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private static void renderBeamBox(PoseStack poseStack, MultiBufferSource bufferSource,
                                      float radius, float length, float vScroll,
                                      int r, int g, int b, int a) {
        if (a <= 0) {
            return;
        }
        Matrix4f pose = poseStack.last().pose();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.beaconBeam(BEAM_TEXTURE, true));

        float v0 = vScroll;
        float v1 = vScroll + length * 0.5F;
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;

        // 4側面（四角柱）
        addQuad(pose, consumer, -radius, 0,  radius,  radius, 0,  radius,  radius, length,  radius, -radius, length,  radius, 0, v0, 1, v1, r, g, b, a, light, overlay);
        addQuad(pose, consumer,  radius, 0, -radius, -radius, 0, -radius, -radius, length, -radius,  radius, length, -radius, 0, v0, 1, v1, r, g, b, a, light, overlay);
        addQuad(pose, consumer, -radius, 0, -radius, -radius, 0,  radius, -radius, length,  radius, -radius, length, -radius, 0, v0, 1, v1, r, g, b, a, light, overlay);
        addQuad(pose, consumer,  radius, 0,  radius,  radius, 0, -radius,  radius, length, -radius,  radius, length,  radius, 0, v0, 1, v1, r, g, b, a, light, overlay);
    }

    private static void addQuad(Matrix4f pose, VertexConsumer consumer,
                                float x0, float y0, float z0,
                                float x1, float y1, float z1,
                                float x2, float y2, float z2,
                                float x3, float y3, float z3,
                                float u0, float v0, float u1, float v1,
                                int r, int g, int b, int a, int light, int overlay) {
        consumer.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0)
                .setOverlay(overlay).setLight(light).setNormal(0.0F, 1.0F, 0.0F);
        consumer.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v0)
                .setOverlay(overlay).setLight(light).setNormal(0.0F, 1.0F, 0.0F);
        consumer.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(u1, v1)
                .setOverlay(overlay).setLight(light).setNormal(0.0F, 1.0F, 0.0F);
        consumer.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(u0, v1)
                .setOverlay(overlay).setLight(light).setNormal(0.0F, 1.0F, 0.0F);
    }
}