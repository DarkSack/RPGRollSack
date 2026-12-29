package com.sack.rpgroll.vehicles.drive;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.function.Predicate;

/** Busca el camino más corto al sitio más cercano que valga, extendiéndose poco a poco: cuesta lo mismo que no haya ninguno. */
public final class Flood {
    /** Lo que da {@link Ground} donde no se puede estar. */
    public static final int NONE = Integer.MIN_VALUE;

    public record Spot(int x, int y, int z) {}

    public interface Ground {
        /** A qué altura queda en esa columna viniendo de una a su lado que está en {@code y}; {@link #NONE} si no puede. */
        int at(int x, int z, int y);
    }

    private record Reached(Spot spot, Reached from, double cost) {}

    private final Ground ground;
    private final Predicate<Spot> goal;
    private final Map<Long, Reached> known = new HashMap<>();
    private final PriorityQueue<Reached> edge = new PriorityQueue<>(Comparator.comparingDouble(Reached::cost));
    private Reached end, now;

    public Flood(Spot from, Ground ground, Predicate<Spot> goal) {
        this.ground = ground;
        this.goal = goal;
        add(new Reached(from, null, 0));
    }

    private void add(Reached r) {
        Reached old = known.get(key(r.spot.x, r.spot.z));
        if (old != null && old.cost <= r.cost) return;
        known.put(key(r.spot.x, r.spot.z), r);
        edge.add(r);
    }

    private static long key(int x, int z) { return (long) x << 32 | z & 0xffffffffL; }

    /** Mira hasta {@code spots} sitios más. Cierto cuando acabó, lo haya encontrado o no. */
    public boolean step(int spots) {
        for (int i = 0; i < spots && end == null; i++) {
            Reached r = edge.poll();
            if (r == null) return true;
            Spot s = r.spot;
            if (r.cost > known.get(key(s.x, s.z)).cost) continue;
            now = r;
            if (goal.test(s)) {
                end = r;
                break;
            }
            int[] side = new int[4];
            for (int d = 0; d < 4; d++) side[d] = go(r, d == 0 ? 1 : d == 1 ? -1 : 0, d == 2 ? 1 : d == 3 ? -1 : 0, 1);
            // En diagonal, solo si también se cabe por los dos lados: si no, se comería la esquina
            for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
                if (side[dx] != NONE && side[2 + dz] != NONE) go(r, dx == 0 ? 1 : -1, dz == 0 ? 1 : -1, Math.sqrt(2));
            }
        }
        return end != null || edge.isEmpty();
    }

    private int go(Reached r, int dx, int dz, double far) {
        Spot s = r.spot;
        int y = ground.at(s.x + dx, s.z + dz, s.y);
        if (y != NONE) add(new Reached(new Spot(s.x + dx, y, s.z + dz), r, r.cost + far + Math.abs(y - s.y) * .5));
        return y;
    }

    /** Lo que se anda hasta el sitio que se está mirando. */
    public double cost() { return now.cost; }

    /** Del primer paso al último, sin contar el sitio de partida; null si no hay camino. */
    public List<Spot> path() { return end == null ? null : path(end.spot); }

    /** Lo mismo, hasta un sitio que ya miró. */
    public List<Spot> path(Spot to) {
        List<Spot> out = new ArrayList<>();
        for (Reached r = known.get(key(to.x, to.z)); r.from != null; r = r.from) out.addFirst(r.spot);
        return out;
    }
}
