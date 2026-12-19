package com.gems.mod;

import net.minecraft.server.level.ServerPlayer;
import java.util.*;

/** Timed per-player flags and counters. */
public class Flags {
    private static final Map<UUID, Map<String, Long>> FLAGS = new HashMap<>();
    private static final Map<UUID, Map<String, Integer>> COUNT = new HashMap<>();

    public static void set(ServerPlayer p, String key, int ticks) { FLAGS.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).put(key, Scheduler.now + ticks); }
    public static boolean active(ServerPlayer p, String key) {
        var m = FLAGS.get(p.getUUID()); if (m == null) return false;
        Long e = m.get(key); return e != null && e > Scheduler.now;
    }
    public static void clear(ServerPlayer p, String key) { var m = FLAGS.get(p.getUUID()); if (m != null) m.remove(key); }
    public static int inc(ServerPlayer p, String key) { return COUNT.computeIfAbsent(p.getUUID(), k -> new HashMap<>()).merge(key, 1, Integer::sum); }
    public static int count(ServerPlayer p, String key) { return COUNT.getOrDefault(p.getUUID(), Map.of()).getOrDefault(key, 0); }
    public static void reset(ServerPlayer p, String key) { var m = COUNT.get(p.getUUID()); if (m != null) m.remove(key); }
}
