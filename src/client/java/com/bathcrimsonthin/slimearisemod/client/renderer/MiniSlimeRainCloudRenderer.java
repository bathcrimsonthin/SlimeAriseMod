package com.bathcrimsonthin.slimearisemod.client.renderer;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import com.bathcrimsonthin.slimearisemod.entity.MiniSlimeRainCloudEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * 小サイズの雲スライムから目と口を抜いたモデルを描画するレンダラー
 */
public class MiniSlimeRainCloudRenderer extends EntityRenderer<MiniSlimeRainCloudEntity> {

    private static final ResourceLocation OUTER_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "textures/block/cloud_slime_outer.png");
    private static final ResourceLocation INNER_CLOUD_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "textures/block/cloud_slime_inner.png");

    private final ModelPart innerCloudCube;
    private final ModelPart outerSlimeCube;

    public MiniSlimeRainCloudRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.25F;
        this.innerCloudCube = createInnerLayer().bakeRoot();
        this.outerSlimeCube = createOuterLayer().bakeRoot();
    }

    private static LayerDefinition createInnerLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("cube",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, 17.0F, -3.0F, 6.0F, 6.0F, 6.0F),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, 16, 16);
    }

    private static LayerDefinition createOuterLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("outer",
                CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, 16.0F, -4.0F, 8.0F, 8.0F, 8.0F),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, 16, 16);
    }

    @Override
    public void render(MiniSlimeRainCloudEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();

        // 雲の底面(Y=24 * 0.62 / 16 = 0.93)が entity.getY() と一致するように配置し、雨との隙間をなくす
        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        poseStack.translate(0.0D, 0.93D, 0.0D);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));

        // 小サイズ(size=1)の雲スライムと同じ横長シルエット
        poseStack.scale(-2.2F, -0.62F, 2.2F);

        // 1. 内側の白い雲コア（目と口なし）
        VertexConsumer innerConsumer = buffer.getBuffer(RenderType.entitySolid(INNER_CLOUD_TEXTURE));
        this.innerCloudCube.render(poseStack, innerConsumer, packedLight, OverlayTexture.NO_OVERLAY);

        // 2. 外側の半透明スライム層
        VertexConsumer outerConsumer = buffer.getBuffer(RenderType.entityTranslucent(OUTER_TEXTURE));
        this.outerSlimeCube.render(poseStack, outerConsumer, packedLight, OverlayTexture.NO_OVERLAY);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(MiniSlimeRainCloudEntity entity) {
        return OUTER_TEXTURE;
    }
}