package com.ssscript.taczfixes.client.particle;

import com.ssscript.taczfixes.TaczFixesMod;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

public final class MetalSparkParticle extends TextureSheetParticle {
    private final SpriteSet sprites;

    private MetalSparkParticle(ClientLevel level, double x, double y, double z,
                               double xSpeed, double ySpeed, double zSpeed, SpriteSet sprites) {
        super(level, x, y, z, xSpeed, ySpeed, zSpeed);
        this.sprites = sprites;
        this.xd = xSpeed;
        this.yd = ySpeed;
        this.zd = zSpeed;
        this.lifetime = 36 + level.random.nextInt(13);
        this.gravity = 0.9F;
        this.friction = 0.96F;
        this.quadSize = 0.075F + level.random.nextFloat() * 0.035F;
        this.hasPhysics = true;
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.removed) {
            this.setSpriteFromAge(this.sprites);
            float remaining = 1.0F - (float) this.age / this.lifetime;
            this.alpha = Math.min(1.0F, remaining * 4.0F);
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_LIT;
    }

    @Override
    public int getLightColor(float partialTick) {
        return 0xF000F0;
    }

    public static void registerProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(TaczFixesMod.METAL_SPARK_PARTICLE.get(), Provider::new);
    }

    private static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        private Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level,
                                       double x, double y, double z,
                                       double xSpeed, double ySpeed, double zSpeed) {
            return new MetalSparkParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, this.sprites);
        }
    }
}
