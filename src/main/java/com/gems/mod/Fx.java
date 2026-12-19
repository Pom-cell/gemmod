package com.gems.mod;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Every ability particle goes through here so size / density can be tuned in one place. */
public class Fx {
    /** make coloured (dust) particles this many times bigger */
    public static final float DUST_SCALE = 1.5f;
    /** make particle clouds this many times wider */
    public static final double SPREAD = 1.3;

    public static DustParticleOptions dust(int rgb, float scale) { return new DustParticleOptions(rgb, scale * DUST_SCALE); }

    public static MutableComponent colored(String s, int rgb) {
        return Component.literal(s).withStyle(Style.EMPTY.withColor(TextColor.fromRgb(rgb)));
    }

    /** same arguments as ServerLevel.sendParticles, but denser and wider so abilities are easy to see */
    public static void p(ServerLevel l, ParticleOptions o, double x, double y, double z, int n, double dx, double dy, double dz, double speed) {
        double mult = n <= 3 ? 2.5 : n <= 15 ? 2.0 : n <= 60 ? 1.4 : 1.0;
        int count = (int) Math.min(400, Math.max(1, Math.round(n * mult)));
        l.sendParticles(o, x, y, z, count, dx * SPREAD, dy * SPREAD, dz * SPREAD, speed);
    }

    /**
     * Particles in a ring AROUND a spot (never closer than minR), so effects around a player don't cover that
     * player's screen. `feet` is the player's position; y0..y1 is the height range above it.
     */
    public static void ring(ServerLevel l, Vec3 feet, ParticleOptions o, int n, double minR, double maxR, double y0, double y1) {
        int count = (int) Math.min(250, Math.round(n * 1.5));
        for (int i = 0; i < count; i++) {
            double a = l.getRandom().nextDouble() * Math.PI * 2;
            double r = minR + l.getRandom().nextDouble() * (maxR - minR);
            double y = y0 + l.getRandom().nextDouble() * (y1 - y0);
            l.sendParticles(o, feet.x + Math.cos(a) * r, feet.y + y, feet.z + Math.sin(a) * r, 1, 0, 0, 0, 0.01);
        }
    }
}
