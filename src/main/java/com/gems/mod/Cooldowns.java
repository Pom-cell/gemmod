package com.gems.mod;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import java.util.*;

/** Per-player cooldowns, each shown as a boss bar that counts down and disappears. */
public class Cooldowns {
    private record Entry(ServerBossEvent bar, long endTick, long totalTicks) {}
    private static final Map<UUID, Map<String, Entry>> ACTIVE = new HashMap<>();
    private static final Map<UUID, Long> DISABLED_UNTIL = new HashMap<>(); // Blackhole "Nullify"

    public static boolean onCooldown(ServerPlayer p, String key) {
        var m = ACTIVE.get(p.getUUID());
        return m != null && m.containsKey(key);
    }

    public static void start(ServerPlayer p, String key, String label, int seconds) {
        start(p, key, Component.literal(label + " cooldown"), BossEvent.BossBarColor.WHITE, seconds);
    }

    public static void start(ServerPlayer p, String key, Component title, BossEvent.BossBarColor color, int seconds) {
        long now = p.level().getServer().getTickCount();
        long total = seconds * 20L;
        ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), title, color, BossEvent.BossBarOverlay.PROGRESS);
        bar.addPlayer(p);
        ACTIVE.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).put(key, new Entry(bar, now + total, total));
    }

    public static void disableGems(ServerPlayer p, int seconds) {
        DISABLED_UNTIL.put(p.getUUID(), p.level().getServer().getTickCount() + seconds * 20L);
    }
    public static boolean gemsDisabled(ServerPlayer p) {
        Long until = DISABLED_UNTIL.get(p.getUUID());
        return until != null && until > p.level().getServer().getTickCount();
    }

    public static void tick(MinecraftServer server) {
        long now = server.getTickCount();
        for (var it = ACTIVE.entrySet().iterator(); it.hasNext();) {
            var me = it.next();
            for (var eit = me.getValue().entrySet().iterator(); eit.hasNext();) {
                Entry e = eit.next().getValue();
                long left = e.endTick - now;
                if (left <= 0) { e.bar.removeAllPlayers(); eit.remove(); }
                else e.bar.setProgress((float) left / e.totalTicks);
            }
            if (me.getValue().isEmpty()) it.remove();
        }
    }
}
