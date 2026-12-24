package com.radar.bathhouse.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** A big soft puff of smoke or steam. It fades in and out, drifts, and lets the puffs behind it shine through. */
final class HazeParticle extends TextureSheetParticle {
    /** Like the translucent sheet of the game, but puffs do not cut holes into each other. */
    private static final ParticleRenderType SHEET = new ParticleRenderType() {
        @Override
        public BufferBuilder begin(Tesselator tesselator, TextureManager textures) {
            RenderSystem.depthMask(false);
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            return tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        }

        @Override
        public String toString() {
            return "BATHHOUSE_HAZE";
        }
    };
    /** A puff right before one's eyes would only be a grey wall: it fades between these distances. */
    private static final float TOO_CLOSE = 0.5F;
    private static final float CLEAR = 1.7F;

    private final float turn;
    private float density;
    private float growth;

    private HazeParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
        super(level, x, y, z);
        xd = dx;
        yd = dy;
        zd = dz;
        friction = 0.96F;
        hasPhysics = false;
        roll = oRoll = random.nextInt(4) * Mth.HALF_PI;
        turn = (random.nextFloat() - 0.5F) * 0.008F;
        alpha = 0.0F;
    }

    /**
     * @param size    half the width, blocks
     * @param density opacity in the middle of its life, 0..1
     * @param shade   brightness, 0..1
     */
    HazeParticle look(float size, float density, float shade, int lifetime) {
        this.quadSize = size;
        this.density = density;
        this.lifetime = lifetime;
        setColor(shade, shade, shade);
        return this;
    }

    private HazeParticle growing(float growth) {
        this.growth = growth;
        return this;
    }

    @Override
    public void tick() {
        super.tick();
        oRoll = roll;
        roll += turn;
        quadSize += growth;
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        float life = (age + partialTick) / lifetime;
        float faded = Math.min(1.0F, Math.min(life * 5.0F, (1.0F - life) * 3.0F));
        double distance = camera.getPosition().distanceTo(getPos());
        alpha = density * faded * Mth.clamp(((float) distance - TOO_CLOSE) / (CLEAR - TOO_CLOSE), 0.0F, 1.0F);
        if (alpha > 0.0F) {
            super.render(buffer, camera, partialTick);
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return SHEET;
    }

    static ParticleProvider<SimpleParticleType> smoke(SpriteSet sprites) {
        return (type, level, x, y, z, dx, dy, dz) -> {
            HazeParticle puff = new HazeParticle(level, x, y, z, dx, dy, dz);
            puff.pickSprite(sprites);
            return puff.look(0.8F, 0.4F, 0.35F, 60 + level.random.nextInt(40));
        };
    }

    static ParticleProvider<SimpleParticleType> steam(SpriteSet sprites) {
        return (type, level, x, y, z, dx, dy, dz) -> {
            HazeParticle puff = new HazeParticle(level, x, y, z, dx, dy + 0.02, dz);
            puff.pickSprite(sprites);
            return puff.look(0.45F, 0.5F, 0.95F, 40 + level.random.nextInt(30)).growing(0.008F);
        };
    }

    static ParticleProvider<SimpleParticleType> wisp(SpriteSet sprites) {
        return (type, level, x, y, z, dx, dy, dz) -> {
            HazeParticle puff = new HazeParticle(level, x, y, z, dx, dy + 0.012, dz);
            puff.pickSprite(sprites);
            return puff.look(0.16F, 0.4F, 0.95F, 30 + level.random.nextInt(25)).growing(0.006F);
        };
    }
}
