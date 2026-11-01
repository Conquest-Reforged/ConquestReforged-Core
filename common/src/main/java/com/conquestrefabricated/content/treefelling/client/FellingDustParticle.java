package com.conquestrefabricated.content.treefelling.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.util.RandomSource;

/**
 * Dust off the ground where a felled trunk lands: a big soft puff that billows out, rises a little, swells and
 * thins away. The texture is a neutral puff; the colour comes from the ground (see {@code FallingTree#dust}).
 */
@Environment(EnvType.CLIENT)
public class FellingDustParticle extends SingleQuadParticle {

    private final float startSize;
    private final float peakAlpha;
    private final float spin;

    protected FellingDustParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                                  TextureAtlasSprite sprite, ColorParticleOption colour, RandomSource random) {
        super(level, x, y, z, sprite);
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        // Small random shade, so a cloud of them isn't one flat colour.
        float shade = 0.9F + random.nextFloat() * 0.15F;
        setColor(Math.min(1, colour.getRed() * shade), Math.min(1, colour.getGreen() * shade), Math.min(1, colour.getBlue() * shade));
        this.startSize = 1.0F + random.nextFloat() * 1.0F;
        this.quadSize = startSize;
        // The texture is itself soft and only two-thirds opaque at its heart.
        this.peakAlpha = 0.85F + random.nextFloat() * 0.15F;
        this.alpha = 0;
        this.lifetime = 60 + random.nextInt(50);
        this.gravity = -0.003F; // drifts up
        this.friction = 0.93F;
        this.hasPhysics = false;
        this.roll = random.nextFloat() * (float) (Math.PI * 2);
        this.oRoll = roll;
        this.spin = (random.nextFloat() - 0.5F) * 0.03F;
    }

    @Override
    public void tick() {
        super.tick();
        float t = (float) age / lifetime;
        // Billows out fast, then hangs and thins.
        quadSize = startSize * (1 + 1.8F * (1 - (1 - t) * (1 - t)));
        float in = Math.min(1, age / 3.0F);
        float out = 1 - t * t;
        alpha = peakAlpha * in * out;
        oRoll = roll;
        roll += spin;
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    @Environment(EnvType.CLIENT)
    public static class Provider implements ParticleProvider<ColorParticleOption> {

        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(ColorParticleOption colour, ClientLevel level, double x, double y, double z,
                                       double xd, double yd, double zd, RandomSource random) {
            return new FellingDustParticle(level, x, y, z, xd, yd, zd, sprites.get(random), colour, random);
        }
    }
}
