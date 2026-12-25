package com.bathcrimsonthin.slimearisemod.client.renderer;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import com.bathcrimsonthin.slimearisemod.client.model.DJSlimeModel;
import com.bathcrimsonthin.slimearisemod.entity.DjSlimeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class DjSlimeRenderer extends MobRenderer<DjSlimeEntity, DJSlimeModel> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "textures/entity/dj_slime.png");

    public DjSlimeRenderer(EntityRendererProvider.Context context) {
        super(context, new DJSlimeModel(context.bakeLayer(DJSlimeModel.LAYER_LOCATION)), 0.25F);
    }

    @Override
    public ResourceLocation getTextureLocation(DjSlimeEntity entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(DjSlimeEntity entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(0.999F, 0.999F, 0.999F);
        poseStack.translate(0.0D, 0.001D, 0.0D);

        float size = (float) entity.getSize();
        float squish = Mth.lerp(partialTick, entity.oSquish, entity.squish) / (size * 0.5F + 1.0F);
        float inv = 1.0F / (squish + 1.0F);
        poseStack.scale(inv * size, 1.0F / inv * size, inv * size);
    }

    @Override
    public void render(DjSlimeEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        this.shadowRadius = 0.25F * (float) entity.getSize();

        poseStack.pushPose();

        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        float headYaw = Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot);
        float netHeadYaw = headYaw - bodyYaw;
        float headPitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
        float ageInTicks = this.getBob(entity, partialTick);

        // 死亡時の横倒し回転（deathTime）および向き回転を適用
        this.setupRotations(entity, poseStack, ageInTicks, bodyYaw, partialTick, 1.0F);
        this.scale(entity, poseStack, partialTick);

        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0D, -1.501D, 0.0D);

        float limbSwingAmount = 0.0F;
        float limbSwing = 0.0F;
        if (entity.isAlive()) {
            limbSwingAmount = entity.walkAnimation.speed(partialTick);
            limbSwing = entity.walkAnimation.position(partialTick);
            if (limbSwingAmount > 1.0F) {
                limbSwingAmount = 1.0F;
            }
        }
        this.model.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);

        int overlay = getOverlayCoords(entity, this.getWhiteOverlayProgress(entity, partialTick));

        // 1. コア（ジュークボックス柄）・目・口・サングラス・ヘッドホン（不透明パーツ）
        VertexConsumer opaqueConsumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        this.model.renderOpaqueParts(poseStack, opaqueConsumer, packedLight, overlay, 0xFFFFFFFF);

        // 2. 外側の半透明ゼリー層
        if (!entity.isInvisible()) {
            VertexConsumer translucentConsumer = bufferSource.getBuffer(RenderType.entityTranslucent(TEXTURE));
            this.model.renderOuterGel(poseStack, translucentConsumer, packedLight, overlay, 0xFFFFFFFF);
        }

        poseStack.popPose();

        if (this.shouldShowName(entity)) {
            this.renderNameTag(entity, entity.getDisplayName(), poseStack, bufferSource, packedLight, partialTick);
        }
    }
}