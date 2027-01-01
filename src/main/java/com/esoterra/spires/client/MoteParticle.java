package com.esoterra.spires.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** Dust and seeds hanging in the light of a city by day; at night a few of them glow. In the Deep Gardens they are sparks, magenta, violet and light blue, and rise. */
public final class MoteParticle extends TextureSheetParticle {
    private final float most;
    private final boolean glows;
    private final double sway, rise;

    private MoteParticle(ClientLevel level, double x, double y, double z, double glow, SpriteSet sprites) {
        super(level, x, y, z);
        glows = glow > 0;
        setSprite(sprites.get(random));
        lifetime = 140 + random.nextInt(120);
        quadSize = glows ? 0.035F + random.nextFloat() * 0.025F : 0.022F + random.nextFloat() * 0.022F;
        most = glows ? 0.85F : 0.55F;
        if (glow > 3.5) setColor(0.45F, 0.78F, 1);
        else if (glow > 2.5) setColor(0.66F, 0.42F, 1);
        else if (glow > 1.5) setColor(1, 0.4F, 0.92F);
        else if (glows) setColor(1, 0.86F, 0.5F);
        else setColor(1, 0.97F, 0.86F);
        alpha = 0;
        gravity = 0;
        hasPhysics = false;
        sway = random.nextDouble() * Math.PI * 2;
        rise = glow > 1.5 ? 0.004 + random.nextDouble() * 0.006 : 0;
        xd = (random.nextDouble() - 0.5) * 0.012;
        zd = (random.nextDouble() - 0.5) * 0.012;
        yd = -0.002 - random.nextDouble() * 0.003;
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        double t = age * 0.045 + sway;
        move(xd + Math.sin(t) * 0.004, (glows ? rise : yd) + Math.sin(t * 1.7) * 0.002, zd + Math.cos(t * 0.8) * 0.004);
        float in = Mth.clamp(age / 30F, 0, 1), out = Mth.clamp((lifetime - age) / 40F, 0, 1);
        alpha = most * in * out * (glows ? 0.55F + 0.45F * Mth.sin((float) (age * 0.11 + sway)) : 1);
    }

    @Override
    protected int getLightColor(float partial) { return glows ? 0xF000F0 : super.getLightColor(partial); }

    @Override
    public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }

    record Maker(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double glow, double b, double c) { return new MoteParticle(level, x, y, z, glow, sprites); }
    }
}
