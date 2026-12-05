package com.bathcrimsonthin.slimearisemod.client.particle;

import com.bathcrimsonthin.slimearisemod.SlimeAriseMod;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

import java.io.InputStream;
import java.util.Optional;

/**
 * 配置された縦長 rain.png を輝度・アルファマスクとして読み込み、
 * スライムグリーンに書き換えた動的テクスチャを生成・保持するヘルパー
 */
public final class SlimeRainTextureHelper {

    private static final ResourceLocation SOURCE_MASK =
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "textures/particle/slime_rain.png");
    private static final ResourceLocation GENERATED_ID =
            ResourceLocation.fromNamespaceAndPath(SlimeAriseMod.MOD_ID, "dynamic/slime_rain_tinted");

    private static boolean initialized = false;

    private SlimeRainTextureHelper() {
    }

    public static ResourceLocation getSlimeRainTexture() {
        if (!initialized) {
            initialized = true;
            buildTintedTexture();
        }
        return GENERATED_ID;
    }

    private static void buildTintedTexture() {
        Minecraft mc = Minecraft.getInstance();
        Optional<Resource> resourceOpt = mc.getResourceManager().getResource(SOURCE_MASK);
        if (resourceOpt.isEmpty()) {
            SlimeAriseMod.LOGGER.warn("Missing rain mask texture: {}", SOURCE_MASK);
            return;
        }

        try (InputStream stream = resourceOpt.get().open();
             NativeImage src = NativeImage.read(stream)) {

            int width = src.getWidth();
            int height = src.getHeight();
            NativeImage dst = new NativeImage(width, height, true);

            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int abgr = src.getPixelRGBA(x, y);
                    int alpha = FastColor.ABGR32.alpha(abgr);
                    if (alpha == 0) {
                        dst.setPixelRGBA(x, y, 0);
                        continue;
                    }

                    int r = FastColor.ABGR32.red(abgr);
                    int g = FastColor.ABGR32.green(abgr);
                    int b = FastColor.ABGR32.blue(abgr);

                    // 元テクスチャ（青いrain.png）の最大輝度をマスク値(0.0〜1.0)として抽出
                    float mask = Math.max(r, Math.max(g, b)) / 255.0F;
                    mask = Mth.clamp(0.45F + mask * 0.55F, 0.0F, 1.0F);

                    // スライムグリーン（#68F05E）にマスク輝度を乗算
                    int outR = Mth.clamp((int) (104 * mask), 0, 255);
                    int outG = Mth.clamp((int) (240 * mask), 0, 255);
                    int outB = Mth.clamp((int) (94 * mask), 0, 255);

                    dst.setPixelRGBA(x, y, FastColor.ABGR32.color(alpha, outB, outG, outR));
                }
            }

            DynamicTexture dynamicTexture = new DynamicTexture(dst);
            mc.getTextureManager().register(GENERATED_ID, dynamicTexture);
        } catch (Exception e) {
            SlimeAriseMod.LOGGER.error("Failed to build tinted slime rain texture", e);
        }
    }
}