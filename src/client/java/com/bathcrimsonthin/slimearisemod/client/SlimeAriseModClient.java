package com.bathcrimsonthin.slimearisemod.client;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import com.bathcrimsonthin.slimearisemod.block.ModBlocks;
import com.bathcrimsonthin.slimearisemod.client.model.*;
import com.bathcrimsonthin.slimearisemod.client.particle.BlazeSlimeParticle;
import com.bathcrimsonthin.slimearisemod.client.particle.SlimeRainParticle;
import com.bathcrimsonthin.slimearisemod.client.renderer.*;
import com.bathcrimsonthin.slimearisemod.client.sound.DjSlimeSoundInstance;
import com.bathcrimsonthin.slimearisemod.entity.ModEntities;
import com.bathcrimsonthin.slimearisemod.item.ModItems;
import com.bathcrimsonthin.slimearisemod.particle.ModParticles;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ShieldModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.Material;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class SlimeAriseModClient implements ClientModInitializer {

	// オーバーワールド夜空の星配置データ（X比率 -1..1, Y比率 -1..1, サイズ, 位相）
	private static final float[][] NIGHT_STARS = {
			{-0.72F, -0.82F, 0.015F, 0.0F},
			{ 0.65F, -0.78F, 0.013F, 1.4F},
			{-0.25F, -0.70F, 0.011F, 2.7F},
			{ 0.22F, -0.86F, 0.014F, 4.1F},
			{-0.80F, -0.35F, 0.012F, 0.8F},
			{ 0.78F, -0.30F, 0.015F, 3.3F},
			{-0.55F, -0.15F, 0.010F, 5.0F},
			{ 0.52F, -0.05F, 0.011F, 2.1F},
			{-0.76F,  0.22F, 0.014F, 1.9F},
			{ 0.74F,  0.28F, 0.012F, 4.6F},
			{-0.42F,  0.48F, 0.011F, 3.5F},
			{ 0.38F,  0.54F, 0.014F, 0.5F},
			{-0.78F,  0.76F, 0.015F, 2.9F},
			{ 0.05F,  0.78F, 0.012F, 5.4F},
			{ 0.70F,  0.80F, 0.013F, 1.2F},
			{-0.18F,  0.62F, 0.009F, 4.8F},
			{ 0.58F, -0.52F, 0.010F, 3.9F},
			{-0.58F,  0.65F, 0.010F, 2.3F}
	};

	@Override
	public void onInitializeClient() {
		ModItemTooltips.register();
		// モブ・投擲物に描画用レンダラーを紐付ける
		EntityRendererRegistry.register(ModEntities.BLAZE_SLIME, BlazeSlimeRenderer::new);
		EntityRendererRegistry.register(ModEntities.RABBIT_SLIME, RabbitSlimeRenderer::new);
		EntityRendererRegistry.register(ModEntities.BOMB_SLIME, BombSlimeRenderer::new);
		EntityRendererRegistry.register(ModEntities.WITCH_SLIME, WitchSlimeRenderer::new);
		EntityRendererRegistry.register(ModEntities.ENDER_SLIME, EnderSlimeRenderer::new);
		EntityRendererRegistry.register(ModEntities.PUFFERFISH_SLIME, PufferfishSlimeRenderer::new);
		EntityRendererRegistry.register(ModEntities.ENDER_SLIME_BALL, ThrownItemRenderer::new);
		EntityRendererRegistry.register(ModEntities.STONECUTTER_SLIME, StonecutterSlimeRenderer::new);
		EntityRendererRegistry.register(ModEntities.WITHER_SLIME, WitherSlimeRenderer::new);
		EntityRendererRegistry.register(ModEntities.KING_SLIME, KingSlimeRenderer::new);
		EntityRendererRegistry.register(ModEntities.SLIME_FIELD, SlimeFieldRenderer::new);
		EntityRendererRegistry.register(ModEntities.SLIME_ARROW, SlimeArrowRenderer::new);
		EntityRendererRegistry.register(ModEntities.STICKY_TORCH_PROJECTILE, ThrownItemRenderer::new);
		EntityRendererRegistry.register(ModEntities.SLIME_BOTTLE_PROJECTILE, ThrownItemRenderer::new);
		EntityRendererRegistry.register(ModEntities.SLIME_SOLVENT_PROJECTILE, ThrownItemRenderer::new);
		EntityRendererRegistry.register(ModEntities.EARTH_SLIME, EarthSlimeRenderer::new);
		EntityRendererRegistry.register(ModEntities.EARTH_SPIKE, EarthSpikeRenderer::new);
		EntityRendererRegistry.register(ModEntities.LIQUID_ORB, ThrownItemRenderer::new);
		EntityRendererRegistry.register(ModEntities.SHOCKWAVE_BLOCK, ShockwaveBlockRenderer::new);
		EntityRendererRegistry.register(ModEntities.EARTH_SLIME_BALL_PROJECTILE, ThrownItemRenderer::new);
		EntityRendererRegistry.register(ModEntities.END_CRYSTAL_SLIME, EndCrystalSlimeRenderer::new);
		EntityRendererRegistry.register(ModEntities.CLOUD_SLIME, CloudSlimeRenderer::new);
		EntityRendererRegistry.register(ModEntities.THROWN_CLOUD_SLIME_BALL, ThrownItemRenderer::new);
		EntityRendererRegistry.register(ModEntities.MINI_SLIME_RAIN_CLOUD, MiniSlimeRainCloudRenderer::new);
		EntityRendererRegistry.register(ModEntities.RISING_CLOUD_SLIME, RisingCloudSlimeRenderer::new);
		EntityRendererRegistry.register(ModEntities.FARMLAND_SLIME, FarmlandSlimeRenderer::new);
		EntityRendererRegistry.register(ModEntities.DJ_SLIME, DjSlimeRenderer::new);
		EntityRendererRegistry.register(ModEntities.MOON_SLIME, MoonSlimeRenderer::new);
		EntityRendererRegistry.register(ModEntities.MOON_BEAM, MoonBeamRenderer::new);

		// パーティクルのファクトリ登録
		ParticleFactoryRegistry.getInstance().register(
				ModParticles.BLAZE_SLIME_PARTICLE,
				new BlazeSlimeParticle.Provider()
		);
		ParticleFactoryRegistry.getInstance().register(ModParticles.SLIME_RAIN, SlimeRainParticle.Provider::new);

		// モデルのレイヤー登録
		EntityModelLayerRegistry.registerModelLayer(ModModelLayers.RABBIT_SLIME, RabbitSlimeModel::createInnerBodyLayer);
		EntityModelLayerRegistry.registerModelLayer(ModModelLayers.RABBIT_SLIME_OUTER, RabbitSlimeModel::createOuterBodyLayer);
		EntityModelLayerRegistry.registerModelLayer(ModModelLayers.WITCH_SLIME_INNER, WitchSlimeModel::createInnerBodyLayer);
		EntityModelLayerRegistry.registerModelLayer(ModModelLayers.WITCH_SLIME_OUTER, WitchSlimeModel::createOuterBodyLayer);
		EntityModelLayerRegistry.registerModelLayer(EnderSlimeModel.LAYER_LOCATION, EnderSlimeModel::createBodyLayer);
		EntityModelLayerRegistry.registerModelLayer(
				PufferfishSlimeRenderer.INNER_LAYER,
				PufferfishSlimeRenderer::createInnerBodyLayer
		);
		EntityModelLayerRegistry.registerModelLayer(StonecutterSlimeModel.INNER_LAYER, StonecutterSlimeModel::createInnerBodyLayer);
		EntityModelLayerRegistry.registerModelLayer(StonecutterSlimeModel.OUTER_LAYER, StonecutterSlimeModel::createOuterBodyLayer);
		EntityModelLayerRegistry.registerModelLayer(WitherSlimeModel.INNER_LAYER, WitherSlimeModel::createInnerBodyLayer);
		EntityModelLayerRegistry.registerModelLayer(WitherSlimeModel.OUTER_LAYER, WitherSlimeModel::createOuterBodyLayer);
		EntityModelLayerRegistry.registerModelLayer(WitherSlimeModel.ARMOR_LAYER, WitherSlimeModel::createArmorLayer);
		EntityModelLayerRegistry.registerModelLayer(KingSlimeModel.INNER_LAYER, KingSlimeModel::createInnerBodyLayer);
		EntityModelLayerRegistry.registerModelLayer(KingSlimeModel.OUTER_LAYER, KingSlimeModel::createOuterBodyLayer);
		EntityModelLayerRegistry.registerModelLayer(DJSlimeModel.LAYER_LOCATION, DJSlimeModel::createBodyLayer);

		// 粘着たいまつの炎・透過部分を正しく描画する
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.STICKY_TORCH, RenderType.cutout());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.SLIME_CUSHION, RenderType.translucent());
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.CLOUD_SLIME_BLOCK, RenderType.translucent());

		// 疑似天球を構えたとき(blocking)にモデル位置・角度が切り替わるように登録
		ItemProperties.register(
				ModItems.PSEUDO_CELESTIAL_SPHERE,
				ResourceLocation.withDefaultNamespace("blocking"),
				(stack, level, entity, seed) ->
						entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0F : 0.0F
		);

		ItemProperties.register(
				ModItems.HOWLING_HORN,
				ResourceLocation.withDefaultNamespace("tooting"),
				(stack, level, entity, seed) ->
						entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0F : 0.0F
		);

		// 第1層：バニラ盾専用アトラス(Sheets.SHIELD_SHEET)から基本シールドを取得
		final Material baseShieldMaterial = new Material(
				Sheets.SHIELD_SHEET,
				ResourceLocation.withDefaultNamespace("entity/shield_base_nopattern")
		);

		// 第3層：EarthSlimeRenderer と同じテクスチャ
		final ResourceLocation earthSlimeTexture =
				ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "textures/entity/earth_slime.png");

		BuiltinItemRendererRegistry.INSTANCE.register(ModItems.PSEUDO_CELESTIAL_SPHERE, (stack, mode, matrices, vertexConsumers, light, overlay) -> {
			ShieldModel shieldModel = new ShieldModel(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.SHIELD));

			matrices.pushPose();
			matrices.scale(1.0F, -1.0F, -1.0F);

			// 1. 基本のシールド（持ち手＋金属縁＋木の枠）を描画
			VertexConsumer baseConsumer = baseShieldMaterial.sprite().wrap(
					ItemRenderer.getFoilBufferDirect(
							vertexConsumers,
							shieldModel.renderType(baseShieldMaterial.atlasLocation()),
							true,
							stack.hasFoil()
					)
			);
			shieldModel.handle().render(matrices, baseConsumer, light, overlay);
			shieldModel.plate().render(matrices, baseConsumer, light, overlay);

			// 2. 盾の前面パネル内側にピッタリ収まる「オーバーワールド夜空（深紺＋瞬く星々）」を描画
			renderOverworldNightSkyOnShield(matrices, vertexConsumers);

			// 3. 盾から一切飛び出さず「盾の窓の奥空間」に浮いて見える立体キューブの地球を描画
			renderInteriorEarthCubeOnShield(matrices, vertexConsumers, earthSlimeTexture);

			matrices.popPose();
		});

		DjSlimeSoundInstance.register();
	}

	/**
	 * 盾前面の金属縁の内側（X: -0.3125..0.3125, Y: -0.625..0.625）に
	 * オーバーワールドの夜空（深紺グラデーション ＋ 瞬く星々）を描画する
	 */
	private static void renderOverworldNightSkyOnShield(PoseStack matrices, MultiBufferSource vertexConsumers) {
		float minX = -0.3125F;
		float maxX =  0.3125F;
		float minY = -0.625F;
		float maxY =  0.625F;
		float skyZ = -0.127F;

		Matrix4f pose = matrices.last().pose();
		VertexConsumer skyConsumer = vertexConsumers.getBuffer(RenderType.gui());

		// 1. 深紺グラデーション
		skyConsumer.addVertex(pose, minX, minY, skyZ).setColor(4, 7, 22, 255);
		skyConsumer.addVertex(pose, minX, maxY, skyZ).setColor(12, 24, 58, 255);
		skyConsumer.addVertex(pose, maxX, maxY, skyZ).setColor(12, 24, 58, 255);
		skyConsumer.addVertex(pose, maxX, minY, skyZ).setColor(4, 7, 22, 255);

		// 2. 瞬く星々
		float starZ = -0.1282F;
		float timeSec = (Util.getMillis() % 100000L) / 1000.0F;
		for (float[] star : NIGHT_STARS) {
			float sx = star[0] * 0.28F;
			float sy = star[1] * 0.58F;
			float half = star[2];
			float twinkle = 0.65F + 0.35F * Mth.sin(timeSec * 2.4F + star[3]);
			int alpha = (int) (255 * twinkle);
			int blueTint = (int) (235 + 20 * twinkle);

			skyConsumer.addVertex(pose, sx - half, sy - half, starZ).setColor(255, 255, blueTint, alpha);
			skyConsumer.addVertex(pose, sx - half, sy + half, starZ).setColor(255, 255, blueTint, alpha);
			skyConsumer.addVertex(pose, sx + half, sy + half, starZ).setColor(255, 255, blueTint, alpha);
			skyConsumer.addVertex(pose, sx + half, sy - half, starZ).setColor(255, 255, blueTint, alpha);
		}
	}

	/**
	 * 盾から外側へ突き出させず、夜空窓パネル（Z = -0.129F）上に
	 * カメラ角度に応じた正しい透視投影（擬似3D）で「盾の奥にある立体キューブの地球」を描画する。
	 */
	private static void renderInteriorEarthCubeOnShield(PoseStack matrices, MultiBufferSource vertexConsumers,
														ResourceLocation earthSlimeTexture) {
		Matrix4f pose = matrices.last().pose();

		// カメラ（ビュー空間の原点(0,0,0)）を盾のローカル座標系へ逆変換して視線ベクトルを取得
		Matrix4f invPose = new Matrix4f(pose).invert();
		Vector3f localCamPos = invPose.transformPosition(new Vector3f(0.0F, 0.0F, 0.0F));
		Vector3f toCam = new Vector3f(localCamPos.x, localCamPos.y, localCamPos.z + 0.129F);
		if (toCam.lengthSquared() < 1.0E-6F) {
			toCam.set(0.0F, 0.0F, -1.0F);
		} else {
			toCam.normalize();
		}

		// 盾の前面(-Z側)から見ている場合のみ描画
		if (toCam.z >= -0.02F) {
			return;
		}

		// 窓面からの視線傾き（カメラが +X 側にあれば tiltX > 0、-X 側にあれば tiltX < 0）
		float invNz = 1.0F / (-toCam.z);
		float tiltX = Mth.clamp(toCam.x * invNz, -1.0F, 1.0F);
		float tiltY = Mth.clamp(toCam.y * invNz, -1.0F, 1.0F);

		float h = 0.125F;
		float depthFront = 0.045F;
		float depthBack  = 0.135F;

		// 奥行き depth にある中心点 (0, 0, +depth) からカメラ localCamPos への視線が窓面(z=0)を貫く位置は
		// +tilt * depth（深い位置にある奥面ほどカメラ方向へ大きく投影され、手前面との間に見える側の側面が伸びる）
		float fOffX = tiltX * depthFront;
		float fOffY = tiltY * depthFront;
		float fHalf = h * 1.02F;

		float flx = fOffX - fHalf, fty = fOffY - fHalf; // 手前・右上(-X, -Y)
		float flbx = fOffX - fHalf, fby = fOffY + fHalf; // 手前・右下(-X, +Y)
		float frbx = fOffX + fHalf, frby = fOffY + fHalf; // 手前・左下(+X, +Y)
		float frtx = fOffX + fHalf, frty = fOffY - fHalf; // 手前・左上(+X, -Y)

		float bOffX = tiltX * depthBack;
		float bOffY = tiltY * depthBack;
		float bHalf = h * 0.85F;

		float brtx = bOffX - bHalf, brty = bOffY - bHalf; // 奥・右上(-X, -Y)
		float brbx = bOffX - bHalf, brby = bOffY + bHalf; // 奥・右下(-X, +Y)
		float blbx = bOffX + bHalf, blby = bOffY + bHalf; // 奥・左下(+X, +Y)
		float bltx = bOffX + bHalf, blty = bOffY - bHalf; // 奥・左上(+X, -Y)

		// SlimeModel 内部コア（64x32, texOffs(0, 16), size 6x6x6）のUV座標
		float u0  = 0.0F / 64.0F;
		float u6  = 6.0F / 64.0F;
		float u12 = 12.0F / 64.0F;
		float u18 = 18.0F / 64.0F;
		float v16 = 16.0F / 32.0F;
		float v22 = 22.0F / 32.0F;
		float v28 = 28.0F / 32.0F;

		RenderType[] passes = new RenderType[]{
				RenderType.entityCutoutNoCull(earthSlimeTexture),
				RenderType.eyes(earthSlimeTexture)
		};
		float[] sideZLayers  = new float[]{-0.1291F, -0.1292F};
		float[] frontZLayers = new float[]{-0.1295F, -0.1296F};

		for (int p = 0; p < passes.length; p++) {
			VertexConsumer consumer = vertexConsumers.getBuffer(passes[p]);
			float sideZ = sideZLayers[p];
			float frontZ = frontZLayers[p];

			// 右側面 (-X側: カメラが右側 -X にあるとき tiltX < 0 → bOffX < fOffX なので手前面の右辺から左奥へ伸びる)
			if (bOffX < fOffX) {
				addClippedWindowQuad(pose, consumer, sideZ,
						flx, fty, flbx, fby, brbx, brby, brtx, brty,
						u12, v22, u18, v28);
			}
			// 左側面 (+X側: カメラが左側 +X にあるとき tiltX > 0 → bOffX > fOffX なので手前面の左辺から右奥へ伸びる)
			if (bOffX > fOffX) {
				addClippedWindowQuad(pose, consumer, sideZ,
						bltx, blty, blbx, blby, frbx, frby, frtx, frty,
						u0, v22, u6, v28);
			}
			// 上面 (-Y側: カメラが上側 -Y にあるとき tiltY < 0 → bOffY < fOffY なので手前面の上辺から下奥へ伸びる)
			if (bOffY < fOffY) {
				addClippedWindowQuad(pose, consumer, sideZ,
						brtx, brty, flx, fty, frtx, frty, bltx, blty,
						u6, v16, u12, v22);
			}
			// 下面 (+Y側: カメラが下側 +Y にあるとき tiltY > 0 → bOffY > fOffY なので手前面の下辺から上奥へ伸びる)
			if (bOffY > fOffY) {
				addClippedWindowQuad(pose, consumer, sideZ,
						flbx, fby, brbx, brby, blbx, blby, frbx, frby,
						u12, v16, u18, v22);
			}

			// 最後に正面 (-Z側) を手前に描画
			addClippedWindowQuad(pose, consumer, frontZ,
					flx, fty, flbx, fby, frbx, frby, frtx, frty,
					u6, v22, u12, v28);
		}
	}

	/**
	 * 窓枠（X: -0.310..0.310, Y: -0.620..0.620）の内側にクランプしつつ四角形を窓面Zに描画する
	 */
	private static void addClippedWindowQuad(Matrix4f pose, VertexConsumer consumer, float z,
											 float x0, float y0,
											 float x1, float y1,
											 float x2, float y2,
											 float x3, float y3,
											 float u0, float v0, float u1, float v1) {
		float maxW = 0.310F;
		float maxH = 0.620F;

		x0 = Mth.clamp(x0, -maxW, maxW);
		y0 = Mth.clamp(y0, -maxH, maxH);
		x1 = Mth.clamp(x1, -maxW, maxW);
		y1 = Mth.clamp(y1, -maxH, maxH);
		x2 = Mth.clamp(x2, -maxW, maxW);
		y2 = Mth.clamp(y2, -maxH, maxH);
		x3 = Mth.clamp(x3, -maxW, maxW);
		y3 = Mth.clamp(y3, -maxH, maxH);

		consumer.addVertex(pose, x0, y0, z)
				.setColor(255, 255, 255, 255)
				.setUv(u0, v0)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(LightTexture.FULL_BRIGHT)
				.setNormal(0.0F, 0.0F, -1.0F);
		consumer.addVertex(pose, x1, y1, z)
				.setColor(255, 255, 255, 255)
				.setUv(u0, v1)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(LightTexture.FULL_BRIGHT)
				.setNormal(0.0F, 0.0F, -1.0F);
		consumer.addVertex(pose, x2, y2, z)
				.setColor(255, 255, 255, 255)
				.setUv(u1, v1)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(LightTexture.FULL_BRIGHT)
				.setNormal(0.0F, 0.0F, -1.0F);
		consumer.addVertex(pose, x3, y3, z)
				.setColor(255, 255, 255, 255)
				.setUv(u1, v0)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(LightTexture.FULL_BRIGHT)
				.setNormal(0.0F, 0.0F, -1.0F);
	}

	public static class ModModelLayers {
		public static final ModelLayerLocation RABBIT_SLIME = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "rabbit_slime"), "main");
		public static final ModelLayerLocation RABBIT_SLIME_OUTER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "rabbit_slime"), "outer");

		public static final ModelLayerLocation WITCH_SLIME_INNER =
				new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "witch_slime"), "inner");
		public static final ModelLayerLocation WITCH_SLIME_OUTER =
				new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "witch_slime"), "outer");
	}
}