package com.sack.rpgroll.traders.arbitrage;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Busca vueltas de intercambios, recetas y tiendas que dejan ganancia. Puro: se puede usar fuera del hilo principal.
 * <p>
 * Bellman-Ford no vale cuando una receta pide varios ingredientes. Aquí se toma cada nodo que toca un intercambio, se
 * le da coste 1 y se baja el coste de los demás a lo que cuesta fabricarlos desde él. Si el propio nodo sale por menos
 * de 1, hay vuelta.
 * <p>
 * shortcut: un intercambio o receta que da varias cosas se mira cosa por cosa, así que una vuelta que necesite
 * aprovechar dos a la vez no se ve; pasar a programación lineal si aparece un caso real.
 */
public final class ArbitrageDetector {

    private static final int MAX_ROUNDS = 64;
    private static final double EPSILON = 1e-6;

    /** Una arista con los nodos numerados: con miles de recetas, buscar por texto es lo que más tarda. */
    private record Step(Edge edge, int[] inputs, double[] amounts, int output, double amount) {
    }

    private final List<Step> steps = new ArrayList<>();
    private final List<String> names = new ArrayList<>();
    private final Map<String, Integer> ids = new HashMap<>();

    private ArbitrageDetector(Collection<Edge> edges) {
        for (Edge e : new LinkedHashSet<>(edges)) {
            Step s = step(e);
            if (s != null) {
                steps.add(s);
            }
        }
    }

    /** De más a menos ganancia. Solo las que usan algún intercambio de Traders, y cada una una vez. */
    public static List<Cycle> find(Collection<Edge> edges) {
        return new ArbitrageDetector(edges).find();
    }

    private List<Cycle> find() {
        BitSet touched = new BitSet();
        for (Step s : steps) {
            if (s.edge().tradeKey() != null) {
                Arrays.stream(s.inputs()).forEach(touched::set);
                touched.set(s.output());
            }
        }
        // El dinero primero: así el último paso de la vuelta es el que lo paga.
        List<Integer> starts = touched.stream().boxed()
                .sorted(Comparator.comparing((Integer n) -> !names.get(n).startsWith(Edge.MONEY))
                        .thenComparing(names::get)).toList();
        Map<Set<Edge>, Cycle> found = new LinkedHashMap<>();
        for (int start : starts) {
            for (Cycle c : from(start)) {
                Set<Edge> key = new HashSet<>();
                c.steps().forEach(s -> key.add(s.edge()));
                found.putIfAbsent(key, c);
            }
        }
        return found.values().stream().sorted(Comparator.comparingDouble(Cycle::gain).reversed()).toList();
    }

    private int id(String node) {
        return ids.computeIfAbsent(node, n -> {
            names.add(n);
            return names.size() - 1;
        });
    }

    /**
     * Lo que pide y también devuelve no se gasta (las plantillas de herrería). Null si no deja nada, o si no pide
     * nada: un regalo no es una vuelta.
     */
    private Step step(Edge e) {
        if (e.inputs().isEmpty() || !(e.amount() > 0)) {
            return null;
        }
        Map<String, Double> inputs = new TreeMap<>(e.inputs());
        double amount = e.amount();
        if (inputs.size() > 1 && inputs.containsKey(e.output())) {
            amount -= inputs.remove(e.output());
            if (!(amount > 0)) {
                return null;
            }
        }
        return new Step(e, inputs.keySet().stream().mapToInt(this::id).toArray(),
                inputs.values().stream().mapToDouble(d -> d).toArray(), id(e.output()), amount);
    }

    private List<Cycle> from(int start) {
        double[] cost = new double[names.size()];
        Arrays.fill(cost, Double.POSITIVE_INFINITY);
        cost[start] = 1;
        Step[] best = new Step[names.size()];
        boolean changed = true;
        for (int round = 0; round < MAX_ROUNDS && changed; round++) {
            changed = false;
            for (Step s : steps) {
                if (s.output() == start) {
                    continue;
                }
                double c = cost(s, cost);
                if (c < cost[s.output()] * (1 - EPSILON) && !needs(s, s.output(), best)) {
                    cost[s.output()] = c;
                    best[s.output()] = s;
                    changed = true;
                }
            }
        }
        List<Cycle> out = new ArrayList<>();
        for (Step last : steps) {
            if (last.output() == start && cost(last, cost) < 1 - EPSILON) {
                Cycle c = cycle(start, last, best);
                if (c.steps().stream().anyMatch(s -> s.edge().tradeKey() != null)) {
                    out.add(c);
                }
            }
        }
        return out;
    }

    /** Lo que cuesta una unidad de lo que da; infinito si algo de lo que pide no se puede conseguir. */
    private static double cost(Step s, double[] cost) {
        double total = 0;
        for (int i = 0; i < s.inputs().length; i++) {
            total += cost[s.inputs()[i]] * s.amounts()[i];
        }
        return total / s.amount();
    }

    /**
     * ¿Se fabrica alguno de los ingredientes a partir de {@code node}? Entonces sería una vuelta que no pasa por el
     * inicio: sale al empezar desde ella, y aquí bajaría los costes sin fin.
     */
    private static boolean needs(Step s, int node, Step[] best) {
        List<Step> pending = new ArrayList<>(List.of(s));
        BitSet seen = new BitSet();
        while (!pending.isEmpty()) {
            for (int in : pending.removeLast().inputs()) {
                if (in == node) {
                    return true;
                }
                if (best[in] != null && !seen.get(in)) {
                    seen.set(in);
                    pending.add(best[in]);
                }
            }
        }
        return false;
    }

    private Cycle cycle(int start, Step last, Step[] best) {
        Set<Step> order = new LinkedHashSet<>();
        collect(last, start, best, order);
        // Hacia atrás: cuánto hace falta de cada cosa para hacer una vez el último paso.
        double[] need = new double[names.size()];
        List<Cycle.Step> out = new ArrayList<>();
        for (Step s : new ArrayList<>(order).reversed()) {
            double times = s == last ? 1 : need[s.output()] / s.amount();
            for (int i = 0; i < s.inputs().length; i++) {
                need[s.inputs()[i]] += s.amounts()[i] * times;
            }
            out.addFirst(new Cycle.Step(s.edge(), times));
        }
        return new Cycle(names.get(start), last.amount() / need[start], out);
    }

    /** Lo que hace falta antes de cada paso va delante. {@link #needs} garantiza que esto no da vueltas. */
    private static void collect(Step s, int start, Step[] best, Set<Step> order) {
        if (order.contains(s)) {
            return;
        }
        for (int in : s.inputs()) {
            if (in != start) {
                collect(best[in], start, best, order);
            }
        }
        order.add(s);
    }
}
