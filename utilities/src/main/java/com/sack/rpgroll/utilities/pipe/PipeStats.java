package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.device.Device;

import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.LongSupplier;

/** Lo que movió cada extremo en el último minuto, en seis cubos de diez segundos. En memoria: empieza de cero al arrancar. */
public final class PipeStats {
    private static final int BUCKETS = 6;
    private static final int TICKS = 200;

    private static final class Minute {
        final long[] moved = new long[BUCKETS];
        long last;
    }

    private final LongSupplier now;
    private final Map<Device, Minute> all = new WeakHashMap<>();

    public PipeStats(LongSupplier now) {
        this.now = now;
    }

    public void record(Device end, long items) {
        Minute m = all.computeIfAbsent(end, k -> new Minute());
        m.moved[roll(m)] += items;
    }

    public long lastMinute(Device end) {
        Minute m = all.get(end);
        if (m == null) return 0;
        roll(m);
        return Arrays.stream(m.moved).sum();
    }

    /** Vacía los cubos que ya pasaron y dice cuál toca. */
    private int roll(Minute m) {
        long at = now.getAsLong() / TICKS;
        for (long b = Math.max(m.last + 1, at - BUCKETS + 1); b <= at; b++) m.moved[(int) (b % BUCKETS)] = 0;
        m.last = at;
        return (int) (at % BUCKETS);
    }
}
