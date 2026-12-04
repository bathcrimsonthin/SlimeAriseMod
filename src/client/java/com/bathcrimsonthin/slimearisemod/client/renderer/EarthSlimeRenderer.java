package com.bathcrimsonthin.slimearisemod.client.renderer;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import com.bathcrimsonthin.slimearisemod.entity.EarthSlimeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.SlimeModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.SlimeOuterLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class EarthSlimeRenderer extends MobRenderer<EarthSlimeEntity, SlimeModel<EarthSlimeEntity>> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "textures/entity/earth_slime.png");

    public EarthSlimeRenderer(EntityRendererProvider.Context context) {
        super(context, new SlimeModel<>(context.bakeLayer(ModelLayers.SLIME)), 0.25F);

        // 1. 内部コア（this.model）を完全発光させるレイヤー
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, EarthSlimeEntity entity,
                               float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
                if (entity.isInvisible()) {
                    return;
                }
                VertexConsumer glowConsumer = buffer.getBuffer(RenderType.eyes(TEXTURE));
                this.getParentModel().renderToBuffer(
                        poseStack,
                        glowConsumer,
                        LightTexture.FULL_BRIGHT,
                        getOverlayCoords(entity, 0.0F)
                );
            }
        });

        // 2. 外側の星空粘液シェル（バニラ標準の SlimeOuterLayer をそのまま使用）
        this.addLayer(new SlimeOuterLayer<>(this, context.getModelSet()));
    }

    @Override
    public void render(EarthSlimeEntity entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        this.shadowRadius = 0.25F * (float) entity.getSize();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    protected void scale(EarthSlimeEntity entity, PoseStack poseStack, float partialTickTime) {
        float scaleFactor = 0.999F;
        poseStack.scale(scaleFactor, scaleFactor, scaleFactor);
        poseStack.translate(0.0F, 0.001F, 0.0F);
        float size = (float) entity.getSize();
        float squish = Mth.lerp(partialTickTime, entity.oSquish, entity.squish) / (size * 0.5F + 1.0F);
        float invSquish = 1.0F / (squish + 1.0F);
        poseStack.scale(invSquish * size, 1.0F / invSquish * size, invSquish * size);
    }

    @Override
    public ResourceLocation getTextureLocation(EarthSlimeEntity entity) {
        return TEXTURE;
    }
}