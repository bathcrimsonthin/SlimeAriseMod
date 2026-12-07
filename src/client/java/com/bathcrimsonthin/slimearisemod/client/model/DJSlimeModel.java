package com.bathcrimsonthin.slimearisemod.client.model;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import com.bathcrimsonthin.slimearisemod.entity.DjSlimeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

public class DJSlimeModel extends EntityModel<DjSlimeEntity> {

    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "dj_slime"), "main");

    private final ModelPart innerCube;
    private final ModelPart outerCube;
    private final ModelPart glasses;
    private final ModelPart headphone;

    public DJSlimeModel(ModelPart root) {
        this.innerCube = root.getChild("inner_cube");
        this.outerCube = root.getChild("outer_cube");
        this.glasses = root.getChild("glasses");
        this.headphone = root.getChild("headphone");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        // 内核（ジュークボックス柄）・目・口（不透明パーツ）
        PartDefinition innerCube = partdefinition.addOrReplaceChild("inner_cube",
                CubeListBuilder.create()
                        .texOffs(0, 16).addBox(-3.0F, 17.0F, -3.0F, 6.0F, 6.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        innerCube.addOrReplaceChild("eye0",
                CubeListBuilder.create()
                        .texOffs(32, 0).addBox(-3.3F, 18.0F, -3.5F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        innerCube.addOrReplaceChild("eye1",
                CubeListBuilder.create()
                        .texOffs(32, 4).addBox(1.3F, 18.0F, -3.5F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        innerCube.addOrReplaceChild("mouth",
                CubeListBuilder.create()
                        .texOffs(32, 8).addBox(0.0F, 21.0F, -3.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        // 半透明の外皮
        partdefinition.addOrReplaceChild("outer_cube",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.0F, 16.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        // サングラス（水平配置に調整された新座標）
        partdefinition.addOrReplaceChild("glasses",
                CubeListBuilder.create()
                        .texOffs(54, 21).addBox(-4.5F, -6.0F, -4.5F, 0.0F, 3.0F, 5.0F, new CubeDeformation(0.0F))
                        .texOffs(46, 29).addBox(-4.5F, -6.0F, -4.5F, 9.0F, 3.0F, 0.0F, new CubeDeformation(0.0F))
                        .texOffs(54, 21).addBox(4.5F, -6.0F, -4.5F, 0.0F, 3.0F, 5.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 24.0F, 0.0F));

        // ネックバンド式DJヘッドホン一式
        PartDefinition headphone = partdefinition.addOrReplaceChild("headphone",
                CubeListBuilder.create()
                        .texOffs(48, 23).addBox(-3.5F, -3.0F, 3.5F, 7.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 24.0F, 0.3F));

        PartDefinition headphone2 = headphone.addOrReplaceChild("headphone2",
                CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -2.0F, 0.0F, 0.0F, 0.0F, -3.1416F));

        PartDefinition bone3 = headphone2.addOrReplaceChild("bone3",
                CubeListBuilder.create()
                        .texOffs(57, 0).addBox(-2.0F, -3.0F, -1.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-3.5F, 2.0F, 4.5F, 0.0F, -0.7854F, 0.0F));

        bone3.addOrReplaceChild("bone4",
                CubeListBuilder.create()
                        .texOffs(57, 3).addBox(-2.0F, -3.0F, -1.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
                        .texOffs(53, 6).addBox(-5.0F, -3.5F, -1.5F, 3.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-2.0F, 0.0F, 0.0F, 0.0F, -0.7854F, 0.0F));

        PartDefinition bone = headphone.addOrReplaceChild("bone",
                CubeListBuilder.create()
                        .texOffs(57, 0).addBox(-2.0F, -3.0F, -1.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-3.5F, 0.0F, 4.5F, 0.0F, -0.7854F, 0.0F));

        bone.addOrReplaceChild("bone2",
                CubeListBuilder.create()
                        .texOffs(57, 3).addBox(-2.0F, -3.0F, -1.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
                        .texOffs(53, 6).addBox(-5.0F, -3.5F, -1.5F, 3.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-2.0F, 0.0F, 0.0F, 0.0F, -0.7854F, 0.0F));

        return LayerDefinition.create(meshdefinition, 64, 32);
    }

    @Override
    public void setupAnim(DjSlimeEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
    }

    public void renderOpaqueParts(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, int color) {
        this.innerCube.render(poseStack, vertexConsumer, packedLight, packedOverlay, color);
        this.glasses.render(poseStack, vertexConsumer, packedLight, packedOverlay, color);
        this.headphone.render(poseStack, vertexConsumer, packedLight, packedOverlay, color);
    }

    public void renderOuterGel(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, int color) {
        this.outerCube.render(poseStack, vertexConsumer, packedLight, packedOverlay, color);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, int color) {
        renderOpaqueParts(poseStack, vertexConsumer, packedLight, packedOverlay, color);
        renderOuterGel(poseStack, vertexConsumer, packedLight, packedOverlay, color);
    }
}