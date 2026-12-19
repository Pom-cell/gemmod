package com.gems.mod;

import net.minecraft.server.MinecraftServer;
import java.util.*;
import java.util.function.IntConsumer;

/** Tiny tick scheduler used by every timed ability. */
public class Scheduler {
    public static long now = 0;

    private static class Job { long next, end; int period, i; IntConsumer body; Runnable onEnd; }
    private static final List<Job> JOBS = new ArrayList<>();
    private static final List<Job> ADD = new ArrayList<>();

    /** run body every `period` ticks for `duration` ticks (body gets 0,1,2...), then onEnd (nullable) */
    public static void repeat(int period, int duration, IntConsumer body, Runnable onEnd) {
        Job j = new Job(); j.next = now; j.end = now + duration; j.period = period; j.body = body; j.onEnd = onEnd;
        ADD.add(j);
    }
    public static void later(int ticks, Runnable r) { repeat(ticks + 1, ticks, i -> {}, r); }

    public static void tick(MinecraftServer server) {
        now = server.getTickCount();
        JOBS.addAll(ADD); ADD.clear();
        for (Iterator<Job> it = JOBS.iterator(); it.hasNext();) {
            Job j = it.next();
            try {
                if (now >= j.next && now < j.end) { j.body.accept(j.i++); j.next += j.period; }
                if (now >= j.end) { if (j.onEnd != null) j.onEnd.run(); it.remove(); }
            } catch (Exception e) { GemMod.LOG.error("Scheduled job failed", e); it.remove(); }
        }
    }
}
