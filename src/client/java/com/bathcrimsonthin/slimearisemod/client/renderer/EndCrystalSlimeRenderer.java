package com.bathcrimsonthin.slimearisemod.client.renderer;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import com.bathcrimsonthin.slimearisemod.entity.EndCrystalSlimeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.SlimeModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.SlimeOuterLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;

public class EndCrystalSlimeRenderer extends MobRenderer<EndCrystalSlimeEntity, SlimeModel<EndCrystalSlimeEntity>> {

    private static final ResourceLocation SLIME_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "textures/entity/end_crystal_slime.png");
    private static final ResourceLocation END_CRYSTAL_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/end_crystal/end_crystal.png");

    private static final RenderType CRYSTAL_RENDER_TYPE = RenderType.entityCutoutNoCull(END_CRYSTAL_TEXTURE);
    private static final float SIN_45 = (float) Math.sin(Math.PI / 4D);

    private final ModelPart crystalCube;
    private final ModelPart crystalGlass;

    public EndCrystalSlimeRenderer(EntityRendererProvider.Context context) {
        super(context, new SlimeModel<>(context.bakeLayer(ModelLayers.SLIME)), 0.25F);
        this.addLayer(new SlimeOuterLayer<>(this, context.getModelSet()));

        ModelPart crystalRoot = context.bakeLayer(ModelLayers.END_CRYSTAL);
        this.crystalCube = crystalRoot.getChild("cube");
        this.crystalGlass = crystalRoot.getChild("glass");
    }

    /**
     * 現在のフレームにおける内部エンドクリスタルの中心ローカルY座標（地面からの高さ）を計算
     */
    private float getCrystalCenterLocalY(EndCrystalSlimeEntity slime, float partialTicks) {
        int size = slime.getSize();
        float squish = Mth.lerp(partialTicks, slime.oSquish, slime.squish) / (size * 0.5F + 1.0F);
        float verticalStretch = 1.0F / (squish + 1.0F);
        float bob = Mth.sin(((float) slime.tickCount + partialTicks) * 0.15F) * 0.02F * size;
        return (0.26F * size * verticalStretch) + bob;
    }

    @Override
    public void render(EndCrystalSlimeEntity slime, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        this.shadowRadius = 0.25F * (float) slime.getSize();

        float crystalCenterY = this.getCrystalCenterLocalY(slime, partialTicks);

        // 1. 先に内部のエンドクリスタルを描画する
        this.renderInnerCrystal(slime, partialTicks, crystalCenterY, poseStack, buffer, packedLight);

        // 2. その後でスライム本体と半透明の外皮を描画
        super.render(slime, entityYaw, partialTicks, poseStack, buffer, packedLight);

        // 3. 回復中の対象がいる場合、内部のエンドクリスタル中心から相手の中心へクリスタル回復ビームを描画
        int healTargetId = slime.getHealTargetEntityId();
        if (healTargetId != -1) {
            Entity target = slime.level().getEntity(healTargetId);
            if (target instanceof LivingEntity living && living.isAlive()) {
                double slimeX = Mth.lerp(partialTicks, slime.xo, slime.getX());
                double slimeY = Mth.lerp(partialTicks, slime.yo, slime.getY()) + crystalCenterY;
                double slimeZ = Mth.lerp(partialTicks, slime.zo, slime.getZ());

                double targetX = Mth.lerp(partialTicks, living.xo, living.getX());
                double targetY = Mth.lerp(partialTicks, living.yo, living.getY()) + (living.getBbHeight() * 0.5D);
                double targetZ = Mth.lerp(partialTicks, living.zo, living.getZ());

                float dx = (float) (targetX - slimeX);
                // renderCrystalBeams 内部は始点Yに +2.0F、終点Yに +1.35F 程度のオフセットを加えるため、
                // 始点を crystalCenterY - 2.0D に下げ、dy で終点側オフセットを相殺してクリスタル中心⇔相手中心を直結させる
                float dy = (float) (targetY - slimeY - 1.35D);
                float dz = (float) (targetZ - slimeZ);

                poseStack.pushPose();
                poseStack.translate(0.0D, crystalCenterY - 2.0D, 0.0D);
                EnderDragonRenderer.renderCrystalBeams(dx, dy, dz, partialTicks, slime.tickCount, poseStack, buffer, packedLight);
                poseStack.popPose();
            }
        }
    }

    private void renderInnerCrystal(EndCrystalSlimeEntity slime, float partialTicks, float crystalCenterY,
                                    PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();

        int size = slime.getSize();
        float spin = ((float) slime.tickCount + partialTicks) * 3.5F;
        float crystalScale = 0.44F * size;

        poseStack.translate(0.0D, crystalCenterY, 0.0D);
        poseStack.scale(crystalScale, crystalScale, crystalScale);

        VertexConsumer crystalConsumer = buffer.getBuffer(CRYSTAL_RENDER_TYPE);
        int overlay = OverlayTexture.NO_OVERLAY;

        // 外側ガラス殻 1
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        poseStack.mulPose((new Quaternionf()).setAngleAxis((float) (Math.PI / 3D), SIN_45, 0.0F, SIN_45));
        this.crystalGlass.render(poseStack, crystalConsumer, packedLight, overlay);

        // 外側ガラス殻 2
        poseStack.scale(0.875F, 0.875F, 0.875F);
        poseStack.mulPose((new Quaternionf()).setAngleAxis((float) (Math.PI / 3D), SIN_45, 0.0F, SIN_45));
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        this.crystalGlass.render(poseStack, crystalConsumer, packedLight, overlay);

        // 内側マゼンタコア
        poseStack.scale(0.875F, 0.875F, 0.875F);
        poseStack.mulPose((new Quaternionf()).setAngleAxis((float) (Math.PI / 3D), SIN_45, 0.0F, SIN_45));
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        this.crystalCube.render(poseStack, crystalConsumer, packedLight, overlay);

        poseStack.popPose();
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
}