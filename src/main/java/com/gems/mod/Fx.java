package com.gems.mod;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;

/** Every ability particle goes through here so they can all be made bigger / denser in one place. */
public class Fx {
    /** make coloured (dust) particles this many times bigger */
    public static final float DUST_SCALE = 2.2f;
    /** make particle clouds this many times wider */
    public static final double SPREAD = 1.3;

    public static DustParticleOptions dust(int rgb, float scale) { return new DustParticleOptions(rgb, scale * DUST_SCALE); }

    /** same arguments as ServerLevel.sendParticles, but denser and wider so abilities are easy to see */
    public static void p(ServerLevel l, ParticleOptions o, double x, double y, double z, int n, double dx, double dy, double dz, double speed) {
        double mult = n <= 3 ? 2.5 : n <= 15 ? 2.0 : n <= 60 ? 1.6 : 1.25;
        int count = (int) Math.min(500, Math.max(1, Math.round(n * mult)));
        l.sendParticles(o, x, y, z, count, dx * SPREAD, dy * SPREAD, dz * SPREAD, speed);
    }
}
