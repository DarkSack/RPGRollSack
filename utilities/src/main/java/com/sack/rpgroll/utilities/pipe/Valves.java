package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.world.Redstone;
import com.sack.rpgroll.utilities.world.WorldAccess;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.LongSupplier;

/** Lo que deja pasar cada válvula. El cupo del segundo está en memoria. Solo hilo principal. */
public final class Valves {
    /** mB por segundo, sumando los dos sentidos; 0 = sin límite. */
    public static final long[] LIMITS = {0, 100, 250, 500, 1_000, 4_000};
    private static final int SECOND = 20;
    /** Cuánto se recuerda lo último que pasó y lo último que se negó, en ticks. */
    private static final int RECENT = 100;

    /** Por qué pasa o no pasa nada. */
    public enum Why {
        OPEN, CLOSED, NO_SIGNAL, LIMIT, OTHER_FLUID;

        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    private static final class Flow {
        long second = -1;
        long used;
        long refused = -RECENT;
        long passed = -RECENT;
    }

    private final WorldAccess world;
    private final LongSupplier now;
    private final PipeStats stats;
    private final Map<Device, Flow> flows = new WeakHashMap<>();

    public Valves(WorldAccess world, LongSupplier now) {
        this.world = world;
        this.now = now;
        this.stats = new PipeStats(now);
    }

    /** Si está abierta y la señal la deja. */
    public boolean open(Device valve) {
        return !ValveType.closed(valve) && Redstone.of(valve).runs(world, valve.pos);
    }

    /** Si ese líquido puede cruzarla, aunque ya haya pasado lo de este segundo. */
    boolean lets(Device valve, String fluid) {
        String only = valve.data(ValveType.FLUID);
        return open(valve) && (only == null || only.equals(fluid));
    }

    /** Cuánto puede cruzarla ahora de ese líquido. */
    public long room(Device valve, String fluid) {
        if (!open(valve)) return 0;
        if (!lets(valve, fluid)) {
            flow(valve).refused = now.getAsLong();
            return 0;
        }
        long limit = ValveType.limit(valve);
        return limit == 0 ? Long.MAX_VALUE : Math.max(0, limit - flow(valve).used);
    }

    public void passed(Device valve, long mB) {
        Flow f = flow(valve);
        f.used += mB;
        f.passed = now.getAsLong();
        stats.record(valve, (int) mB);
    }

    public Why why(Device valve) {
        if (ValveType.closed(valve)) return Why.CLOSED;
        if (!open(valve)) return Why.NO_SIGNAL;
        long limit = ValveType.limit(valve);
        Flow f = flow(valve);
        if (limit > 0 && f.used >= limit) return Why.LIMIT;
        long t = now.getAsLong();
        return t - f.refused < RECENT && t - f.passed >= RECENT ? Why.OTHER_FLUID : Why.OPEN;
    }

    /** Los mB que la cruzaron en el último minuto, en los dos sentidos. */
    public long lastMinute(Device valve) { return stats.lastMinute(valve); }

    /** Por segundos del reloj y no desde que pasó algo: así no se pierde el rato entre dos empujes. */
    private Flow flow(Device valve) {
        Flow f = flows.computeIfAbsent(valve, k -> new Flow());
        long second = Math.floorDiv(now.getAsLong(), SECOND);
        if (f.second != second) {
            f.second = second;
            f.used = 0;
        }
        return f;
    }
}
