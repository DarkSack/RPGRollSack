package com.sack.rpgroll.cooking.registry;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Vueltas de recetas que devuelven más de lo que gastan. Cada ingrediente es un paso hacia el resultado con razón
 * salida / gasto, como si los demás ingredientes fueran gratis: es una cota prudente, así que puede avisar de más.
 */
public final class GainCheck {

    private static final double EPSILON = 1e-9;
    private static final int MAX_LOOPS = 20;

    /** De cada {@code in} se sacan {@code ratio} de {@code out}. */
    public record Edge(String in, String out, double ratio) {
    }

    private GainCheck() {
    }

    /** Las vueltas con ganancia en las que participa alguna de {@code ours}. */
    public static List<List<String>> gains(Collection<Edge> ours, Collection<Edge> server) {
        // Del servidor, solo lo que puede cerrar una vuelta nuestra: él ya regala por su cuenta, como al copiar plantillas.
        Set<String> after = reach(ours, server, ours.stream().map(Edge::out).toList(), false);
        Set<String> before = reach(ours, server, ours.stream().map(Edge::in).toList(), true);
        List<Edge> edges = Stream.concat(ours.stream(), server.stream())
                .filter(e -> after.contains(e.in()) && before.contains(e.out())).toList();
        Set<List<String>> own = ours.stream().map(e -> List.of(e.in(), e.out())).collect(Collectors.toSet());
        return gains(edges).stream().filter(loop -> IntStream.range(0, loop.size())
                .anyMatch(i -> own.contains(List.of(loop.get(i), loop.get((i + 1) % loop.size()))))).toList();
    }

    private static Set<String> reach(Collection<Edge> ours, Collection<Edge> server, List<String> from, boolean back) {
        Map<String, List<String>> next = new HashMap<>();
        Stream.concat(ours.stream(), server.stream()).forEach(e ->
                next.computeIfAbsent(back ? e.out() : e.in(), k -> new ArrayList<>()).add(back ? e.in() : e.out()));
        Set<String> seen = new HashSet<>(from);
        for (Deque<String> queue = new ArrayDeque<>(seen); !queue.isEmpty(); ) {
            next.getOrDefault(queue.pop(), List.of()).stream().filter(seen::add).forEach(queue::add);
        }
        return seen;
    }

    /** Una vuelta por hallazgo, empezando por su nombre más bajo; como mucho 20. */
    static List<List<String>> gains(Collection<Edge> edges) {
        Map<String, Map<String, Double>> best = new HashMap<>();
        for (Edge e : edges) {
            best.computeIfAbsent(e.in(), k -> new HashMap<>()).merge(e.out(), e.ratio(), Math::max);
        }
        List<List<String>> out = new ArrayList<>();
        while (out.size() < MAX_LOOPS) {
            List<String> loop = loop(best);
            if (loop.isEmpty()) {
                break;
            }
            Collections.rotate(loop, -loop.indexOf(Collections.min(loop)));
            out.add(loop);
            best.get(loop.getFirst()).remove(loop.get(1 % loop.size())); // para encontrar la siguiente
        }
        return out;
    }

    /** Bellman-Ford con −ln(razón): una vuelta con ganancia es un ciclo negativo. */
    private static List<String> loop(Map<String, Map<String, Double>> edges) {
        Map<String, Double> cost = new HashMap<>();
        Map<String, String> previous = new HashMap<>();
        edges.forEach((in, to) -> {
            cost.put(in, 0.0);
            to.keySet().forEach(out -> cost.put(out, 0.0));
        });
        String last = null;
        for (int round = 0; round <= cost.size(); round++) {
            last = null;
            for (Map.Entry<String, Map<String, Double>> from : edges.entrySet()) {
                for (Map.Entry<String, Double> to : from.getValue().entrySet()) {
                    double next = cost.get(from.getKey()) - Math.log(to.getValue());
                    if (next < cost.get(to.getKey()) - EPSILON) {
                        cost.put(to.getKey(), next);
                        previous.put(to.getKey(), from.getKey());
                        last = to.getKey();
                    }
                }
            }
            if (last == null) {
                return List.of();
            }
        }
        for (int i = 0; i < cost.size(); i++) { // hasta caer dentro del ciclo
            last = previous.get(last);
        }
        List<String> loop = new ArrayList<>();
        for (String at = last; loop.isEmpty() || !at.equals(last); at = previous.get(at)) {
            loop.add(at);
        }
        Collections.reverse(loop);
        return loop;
    }
}
