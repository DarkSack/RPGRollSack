package com.sack.rpgroll.traders.arbitrage;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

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

    private ArbitrageDetector() {
    }

    /** De más a menos ganancia. Solo las que usan algún intercambio de Traders, y cada una una vez. */
    public static List<Cycle> find(Collection<Edge> edges) {
        List<Edge> usable = new ArrayList<>();
        Map<Edge, Edge> original = new HashMap<>();
        for (Edge e : new LinkedHashSet<>(edges)) {
            Edge net = net(e);
            if (net != null) {
                usable.add(net);
                original.put(net, e);
            }
        }
        // El dinero primero: así el último paso de la vuelta es el que lo paga.
        Set<String> starts = new TreeSet<>(Comparator.comparing((String n) -> !n.startsWith("money:"))
                .thenComparing(Comparator.naturalOrder()));
        for (Edge e : usable) {
            if (e.tradeKey() != null) {
                starts.addAll(e.inputs().keySet());
                starts.add(e.output());
            }
        }
        Map<Set<Edge>, Cycle> found = new LinkedHashMap<>();
        for (String start : starts) {
            for (Cycle c : from(start, usable, original)) {
                Set<Edge> key = new HashSet<>();
                c.steps().forEach(s -> key.add(s.edge()));
                found.putIfAbsent(key, c);
            }
        }
        return found.values().stream().sorted(Comparator.comparingDouble(Cycle::gain).reversed()).toList();
    }

    /**
     * Lo que pide y también devuelve no se gasta (las plantillas de herrería). Null si no deja nada, o si no pide
     * nada: un regalo no es una vuelta.
     */
    private static Edge net(Edge e) {
        if (e.inputs().isEmpty() || !(e.amount() > 0)) {
            return null;
        }
        Double same = e.inputs().get(e.output());
        if (same == null || e.inputs().size() == 1) {
            return e;
        }
        if (same >= e.amount()) {
            return null;
        }
        Map<String, Double> rest = new HashMap<>(e.inputs());
        rest.remove(e.output());
        return new Edge(e.label(), e.tradeKey(), rest, e.output(), e.amount() - same);
    }

    private static List<Cycle> from(String start, List<Edge> edges, Map<Edge, Edge> original) {
        Map<String, Double> cost = new HashMap<>();
        Map<String, Edge> best = new HashMap<>();
        cost.put(start, 1.0);
        boolean changed = true;
        for (int round = 0; round < MAX_ROUNDS && changed; round++) {
            changed = false;
            for (Edge e : edges) {
                if (e.output().equals(start)) {
                    continue;
                }
                double c = cost(e, cost);
                if (c < cost.getOrDefault(e.output(), Double.POSITIVE_INFINITY) * (1 - EPSILON)
                        && !needs(e, e.output(), best)) {
                    cost.put(e.output(), c);
                    best.put(e.output(), e);
                    changed = true;
                }
            }
        }
        List<Cycle> out = new ArrayList<>();
        for (Edge last : edges) {
            if (last.output().equals(start) && cost(last, cost) < 1 - EPSILON) {
                Cycle c = cycle(start, last, best, original);
                if (c.steps().stream().anyMatch(s -> s.edge().tradeKey() != null)) {
                    out.add(c);
                }
            }
        }
        return out;
    }

    /** Lo que cuesta una unidad de lo que da; infinito si algo de lo que pide no se puede conseguir. */
    private static double cost(Edge e, Map<String, Double> cost) {
        double total = 0;
        for (Map.Entry<String, Double> in : e.inputs().entrySet()) {
            total += cost.getOrDefault(in.getKey(), Double.POSITIVE_INFINITY) * in.getValue();
        }
        return total / e.amount();
    }

    /**
     * ¿Se fabrica alguno de los ingredientes a partir de {@code node}? Entonces sería una vuelta que no pasa por el
     * inicio: sale al empezar desde ella, y aquí bajaría los costes sin fin.
     */
    private static boolean needs(Edge e, String node, Map<String, Edge> best) {
        List<String> pending = new ArrayList<>(e.inputs().keySet());
        Set<String> seen = new HashSet<>();
        while (!pending.isEmpty()) {
            String n = pending.removeLast();
            if (n.equals(node)) {
                return true;
            }
            Edge by = best.get(n);
            if (by != null && seen.add(n)) {
                pending.addAll(by.inputs().keySet());
            }
        }
        return false;
    }

    private static Cycle cycle(String start, Edge last, Map<String, Edge> best, Map<Edge, Edge> original) {
        Set<Edge> order = new LinkedHashSet<>();
        collect(last, start, best, order);
        List<Edge> edges = new ArrayList<>(order);
        // Hacia atrás: cuánto hace falta de cada cosa para hacer una vez el último paso.
        Map<String, Double> need = new HashMap<>();
        List<Cycle.Step> steps = new ArrayList<>();
        for (Edge e : edges.reversed()) {
            double times = e == last ? 1 : need.get(e.output()) / e.amount();
            e.inputs().forEach((in, n) -> need.merge(in, n * times, Double::sum));
            steps.addFirst(new Cycle.Step(original.get(e), times));
        }
        return new Cycle(start, last.amount() / need.get(start), steps);
    }

    /** Lo que hace falta antes de cada paso va delante. {@link #needs} garantiza que esto no da vueltas. */
    private static void collect(Edge e, String start, Map<String, Edge> best, Set<Edge> order) {
        if (order.contains(e)) {
            return;
        }
        for (String in : new TreeSet<>(e.inputs().keySet())) {
            if (!in.equals(start)) {
                collect(best.get(in), start, best, order);
            }
        }
        order.add(e);
    }
}
