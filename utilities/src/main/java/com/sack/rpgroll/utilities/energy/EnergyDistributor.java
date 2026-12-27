package com.sack.rpgroll.utilities.energy;

import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.math.SafeMath;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;

/**
 * Reparto puro de una red de energía en un ciclo: productores a consumidores (por prioridad y round robin), almacenes
 * cubren el déficit y absorben el sobrante. Los enlaces ({@code late}) cobran después de los consumidores, también de los
 * almacenes, y antes de llenar estos. No toca Bukkit; el servicio le pasa nodos y recoge el resultado.
 * La pérdida se redondea hacia abajo en cada transferencia, así que {@code lost ≤ floor(moved×loss/100)}.
 * La energía se conserva: lo que sale de los emisores es lo que reciben los receptores más la pérdida.
 */
public final class EnergyDistributor {

    private EnergyDistributor() {
    }

    /**
     * Un dispositivo en un ciclo. {@code inBudget}/{@code outBudget} son lo que puede recibir/entregar en este ciclo
     * (compartido entre redes si el dispositivo está en varias) y {@code distribute} los descuenta.
     * Es una clase y no un record porque sus campos cambian durante el reparto.
     */
    public static final class Node {
        public final Object key;
        public long stored;
        public final EnergySpec spec;
        public long inBudget;
        public long outBudget;

        public Node(Object key, long stored, EnergySpec spec, long inBudget, long outBudget) {
            this.key = key;
            this.stored = stored;
            this.spec = spec;
            this.inBudget = inBudget;
            this.outBudget = outBudget;
        }

        /** Nodo con presupuestos completos: {@code maxIn×elapsed} y {@code maxOut×elapsed}, saturados. */
        public static Node fresh(Object key, long stored, EnergySpec spec, long elapsedTicks) {
            return new Node(key, stored, spec, SafeMath.mul(spec.maxIn(), elapsedTicks), SafeMath.mul(spec.maxOut(), elapsedTicks));
        }

        long offer() {
            return SafeMath.transfer(stored, Long.MAX_VALUE, outBudget);
        }

        /** Lo que aún puede recibir, ya neto de pérdida (lo que llega, no lo que se envía). */
        long room() {
            return SafeMath.transfer(Long.MAX_VALUE, SafeMath.sub(spec.capacity(), stored), inBudget);
        }
    }

    public record Result(long moved, long lost, int nextRrOffset) {
    }

    private static final class Ctx {
        long cap;
        long moved;
        long lost;
        int extras;
        final int loss;
        final int rr;

        Ctx(long cap, int loss, int rr) {
            this.cap = cap;
            this.loss = loss;
            this.rr = rr;
        }
    }

    /** Ver la descripción de la clase: reparte un ciclo y descuenta los presupuestos de cada nodo. */
    public static Result distribute(List<Node> producers, List<Node> consumers, List<Node> late, List<Node> storages,
                                    long throughput, long elapsedTicks, int lossPercent, int rrOffset) {
        Ctx ctx = new Ctx(SafeMath.mul(Math.max(0, throughput), Math.max(0, elapsedTicks)),
                Math.max(0, Math.min(100, lossPercent)), Math.max(0, rrOffset));
        // Con pérdida total no llega nada: no se gasta energía en vano.
        if (ctx.loss < 100) {
            transfer(producers, consumers, ctx);
            Set<Node> sources = new HashSet<>();
            cover(consumers, storages, sources, ctx);
            transfer(producers, late, ctx);
            cover(late, storages, sources, ctx);
            List<Node> sinks = new ArrayList<>();
            for (Node s : storages) if (!sources.contains(s)) sinks.add(s);
            transfer(producers, sinks, ctx);
        }
        return new Result(ctx.moved, ctx.lost, ctx.rr + ctx.extras & Integer.MAX_VALUE);
    }

    /** Los almacenes dan lo que aún les falta a esos; los que dan van a {@code sources} y no se llenan en este ciclo. */
    private static void cover(List<Node> sinks, List<Node> storages, Set<Node> sources, Ctx ctx) {
        long needy = 0;
        for (Node c : sinks) needy = SafeMath.add(needy, sendable(c.room(), ctx.loss));
        if (needy <= 0 || ctx.cap <= 0) return;
        List<Node> supply = new ArrayList<>();
        for (Node s : storages) if (s.offer() > 0) supply.add(s);
        long before = ctx.moved;
        transfer(supply, sinks, ctx);
        if (ctx.moved > before) sources.addAll(supply);
    }

    /** Mueve de {@code sources} a {@code sinks} lo máximo que permiten ofertas, demanda y el tope restante. */
    private static void transfer(List<Node> sources, List<Node> sinks, Ctx ctx) {
        long offer = 0;
        for (Node s : sources) offer = SafeMath.add(offer, s.offer());
        long demand = 0;
        for (Node s : sinks) demand = SafeMath.add(demand, sendable(s.room(), ctx.loss));
        long amount = Math.min(ctx.cap, Math.min(offer, demand));
        if (amount <= 0) return;

        TreeMap<Integer, List<Node>> groups = new TreeMap<>(Collections.reverseOrder());
        for (Node s : sinks) groups.computeIfAbsent(s.spec.priority(), k -> new ArrayList<>()).add(s);
        long remaining = amount;
        for (List<Node> group : groups.values()) {
            if (remaining <= 0) break;
            remaining -= serve(group, remaining, ctx);
        }
        long sent = amount - remaining;
        ctx.cap -= sent;
        ctx.moved = SafeMath.add(ctx.moved, sent);
        drain(sources, sent, ctx.rr);
    }

    /** Reparte {@code amount} entre un grupo de igual prioridad: partes iguales con tope y el resto por turnos. */
    private static long serve(List<Node> group, long amount, Ctx ctx) {
        int n = group.size();
        int start = n == 0 ? 0 : ctx.rr % n;
        List<Node> active = new ArrayList<>();
        List<Long> caps = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Node node = group.get((start + i) % n);
            long cap = sendable(node.room(), ctx.loss);
            if (cap > 0) {
                active.add(node);
                caps.add(cap);
            }
        }
        // Se acumula lo enviado a cada uno y se aplica una sola vez: redondear la pérdida por ronda dejaría pasar la capacidad.
        java.util.IdentityHashMap<Node, Long> sent = new java.util.IdentityHashMap<>();
        List<Node> active0 = new ArrayList<>(active);
        long left = amount;
        while (left > 0 && !active.isEmpty()) {
            long share = left / active.size();
            List<Node> nextNodes = new ArrayList<>();
            List<Long> nextCaps = new ArrayList<>();
            if (share == 0) {
                // Menos unidades que receptores: una a cada uno, empezando por el turno.
                for (int i = 0; i < active.size() && left > 0; i++) {
                    sent.merge(active.get(i), 1L, Long::sum);
                    left--;
                    ctx.extras++;
                }
                break;
            }
            for (int i = 0; i < active.size(); i++) {
                long cap = caps.get(i);
                long g = Math.min(share, cap);
                sent.merge(active.get(i), g, Long::sum);
                left -= g;
                if (cap > g) {
                    nextNodes.add(active.get(i));
                    nextCaps.add(cap - g);
                }
            }
            active = nextNodes;
            caps = nextCaps;
        }
        for (Node node : active0) {
            Long v = sent.get(node);
            if (v != null) give(node, v, ctx);
        }
        return amount - left;
    }

    private static void give(Node n, long sent, Ctx ctx) {
        long lost = lossOf(sent, ctx.loss);
        long received = sent - lost;
        n.stored = SafeMath.add(n.stored, received);
        n.inBudget = Math.max(0, n.inBudget - received);
        ctx.lost = SafeMath.add(ctx.lost, lost);
    }

    /** Cobra {@code amount} a los emisores en orden, empezando por el turno. */
    private static void drain(List<Node> sources, long amount, int rr) {
        int n = sources.size();
        long left = amount;
        for (int i = 0; i < n && left > 0; i++) {
            Node s = sources.get((rr % n + i) % n);
            long take = Math.min(left, s.offer());
            s.stored -= take;
            s.outBudget = Math.max(0, s.outBudget - take);
            left -= take;
        }
    }

    /** Pérdida redondeada hacia abajo de {@code sent×loss/100}, sin desbordar. */
    private static long lossOf(long sent, int loss) {
        return (sent / 100) * loss + (sent % 100) * loss / 100;
    }

    /** Mayor cantidad enviada cuyo neto tras la pérdida cabe en {@code room}. */
    private static long sendable(long room, int loss) {
        if (room <= 0 || loss >= 100) return 0;
        if (loss == 0) return room;
        long keep = 100 - loss;
        long a = SafeMath.add(SafeMath.mul(room / keep, 100), (room % keep * 100 + keep - 1) / keep);
        while (a > 0 && a - lossOf(a, loss) > room) a--;
        return a;
    }
}
