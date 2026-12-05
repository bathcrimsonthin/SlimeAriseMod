package com.bathcrimsonthin.slimearisemod.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * バニラ標準のパーティクルアトラス(PARTICLE_SHEET_TRANSLUCENT)を使いつつ、
 * 上から下へ高速スクロールする縦長雨カーテンを描画するパーティクル
 */
public class SlimeRainParticle extends TextureSheetParticle {

    private final int columnIndex;
    private final float vOffsetSeed;
    private final float dropLength;

    protected SlimeRainParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z, 0.0D, 0.0D, 0.0D);
        this.xd = 0.0D;
        this.yd = 0.0D;
        this.zd = 0.0D;
        this.hasPhysics = false;
        this.lifetime = 8 + this.random.nextInt(4);

        this.columnIndex = this.random.nextInt(4);
        this.vOffsetSeed = this.random.nextFloat();
        this.dropLength = 3.2F + this.random.nextFloat() * 1.4F;

        // 元テクスチャ(rain.png)の青みを抑え、スライムグリーンに発色させる
        this.rCol = 0.45F;
        this.gCol = 1.0F;
        this.bCol = 0.25F;

        this.pickSprite(sprites);
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;

        if (this.age++ >= this.lifetime) {
            this.remove();
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        Vec3 camPos = camera.getPosition();
        float topX = (float) (Mth.lerp(partialTicks, this.xo, this.x) - camPos.x);
        float topY = (float) (Mth.lerp(partialTicks, this.yo, this.y) - camPos.y);
        float topZ = (float) (Mth.lerp(partialTicks, this.zo, this.z) - camPos.z);

        float actualLength = computeClippedLength();
        if (actualLength <= 0.05F) {
            return;
        }
        float bottomY = topY - actualLength;

        // カメラ方向を向く水平ビルボードベクトル（幅 0.16F で統一）
        double dx = this.x - camPos.x;
        double dz = this.z - camPos.z;
        double dist = Math.sqrt(dx * dx + dz * dz);
        float halfWidth = 0.16F;
        float offX = dist > 1.0E-4D ? (float) (-dz / dist) * halfWidth : halfWidth;
        float offZ = dist > 1.0E-4D ? (float) (dx / dist) * halfWidth : 0.0F;

        float spriteWidth = this.sprite.getU1() - this.sprite.getU0();
        float spriteHeight = this.sprite.getV1() - this.sprite.getV0();

        float u0 = this.sprite.getU0() + spriteWidth * (this.columnIndex * 0.25F);
        float u1 = u0 + spriteWidth * 0.25F;

        // V=0が上端・V=1が下端のため、時間経過で 1.0 -> 0.0 へ減少させて「上から下へ」降らせる
        float scroll = ((this.age + partialTicks) * 0.12F + this.vOffsetSeed) % 1.0F;
        float reverseScroll = 1.0F - scroll;
        float windowHeight = Math.min(0.45F, actualLength * 0.12F);
        float vStartRatio = reverseScroll * (1.0F - windowHeight);
        float v0 = this.sprite.getV0() + spriteHeight * vStartRatio;
        float v1 = v0 + spriteHeight * windowHeight;

        float lifeRatio = (this.age + partialTicks) / (float) this.lifetime;
        float alpha = Mth.sin(Mth.clamp(lifeRatio, 0.0F, 1.0F) * (float) Math.PI) * 0.92F;

        int light = this.getLightColor(partialTicks);

        // 表面
        buffer.addVertex(topX - offX, topY, topZ - offZ)
                .setUv(u0, v0)
                .setColor(this.rCol, this.gCol, this.bCol, alpha)
                .setLight(light);
        buffer.addVertex(topX + offX, topY, topZ + offZ)
                .setUv(u1, v0)
                .setColor(this.rCol, this.gCol, this.bCol, alpha)
                .setLight(light);
        buffer.addVertex(topX + offX, bottomY, topZ + offZ)
                .setUv(u1, v1)
                .setColor(this.rCol, this.gCol, this.bCol, alpha)
                .setLight(light);
        buffer.addVertex(topX - offX, bottomY, topZ - offZ)
                .setUv(u0, v1)
                .setColor(this.rCol, this.gCol, this.bCol, alpha)
                .setLight(light);

        // 裏面（反対側から見たときのカリング防止）
        buffer.addVertex(topX + offX, topY, topZ + offZ)
                .setUv(u1, v0)
                .setColor(this.rCol, this.gCol, this.bCol, alpha)
                .setLight(light);
        buffer.addVertex(topX - offX, topY, topZ - offZ)
                .setUv(u0, v0)
                .setColor(this.rCol, this.gCol, this.bCol, alpha)
                .setLight(light);
        buffer.addVertex(topX - offX, bottomY, topZ - offZ)
                .setUv(u0, v1)
                .setColor(this.rCol, this.gCol, this.bCol, alpha)
                .setLight(light);
        buffer.addVertex(topX + offX, bottomY, topZ + offZ)
                .setUv(u1, v1)
                .setColor(this.rCol, this.gCol, this.bCol, alpha)
                .setLight(light);
    }

    private float computeClippedLength() {
        int maxSteps = Mth.ceil(this.dropLength);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dy = 0; dy <= maxSteps; dy++) {
            double checkY = this.y - dy;
            cursor.set(Mth.floor(this.x), Mth.floor(checkY), Mth.floor(this.z));
            double surface = Math.max(
                    this.level.getBlockState(cursor).getCollisionShape(this.level, cursor)
                            .max(Direction.Axis.Y, this.x - cursor.getX(), this.z - cursor.getZ()),
                    this.level.getFluidState(cursor).getHeight(this.level, cursor)
            );
            if (surface > 0.0D) {
                double stopY = cursor.getY() + surface;
                if (stopY <= this.y) {
                    return (float) Math.min(this.dropLength, this.y - stopY);
                }
            }
        }
        return this.dropLength;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                                       double x, double y, double z,
                                       double xSpeed, double ySpeed, double zSpeed) {
            return new SlimeRainParticle(level, x, y, z, this.sprites);
        }
    }
}