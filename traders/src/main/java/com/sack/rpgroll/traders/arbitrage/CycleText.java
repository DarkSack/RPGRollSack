package com.sack.rpgroll.traders.arbitrage;

import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Una vuelta en texto, igual para la consola y para el comando. */
public final class CycleText {

    private CycleText() {
    }

    /** {@code 2 × granjero/pan: 10 gold → 16 bread}. Los pasos internos no salen. */
    public static List<String> steps(Cycle cycle) {
        Map<String, String> chosen = new HashMap<>(); // qué opción se usó en «cualquiera de estos»
        List<String> out = new ArrayList<>();
        for (Cycle.Step step : cycle.steps()) {
            Edge e = step.edge();
            if (e.label() == null) {
                chosen.put(e.output(), e.inputs().keySet().iterator().next());
                continue;
            }
            String times = number(step.times());
            String inputs = new TreeMap<>(e.inputs()).entrySet().stream()
                    .map(i -> number(i.getValue()) + " " + name(chosen.getOrDefault(i.getKey(), i.getKey())))
                    .collect(Collectors.joining(" + "));
            out.add((times.equals("1") ? "" : times + " × ") + e.label() + ": " + inputs + " → "
                    + number(e.amount()) + " " + name(e.output()));
        }
        return out;
    }

    /** Ganancia de cada vuelta: 1.125 es {@code 12.5}. */
    public static String percent(Cycle cycle) {
        return new DecimalFormat("#.#", DecimalFormatSymbols.getInstance(Locale.ROOT))
                .format((cycle.gain() - 1) * 100);
    }

    private static String number(double value) {
        DecimalFormat f = new DecimalFormat("#.####", DecimalFormatSymbols.getInstance(Locale.ROOT));
        f.setRoundingMode(RoundingMode.HALF_UP);
        return f.format(value);
    }

    private static String name(String node) {
        if (node.startsWith(Edge.MONEY)) {
            return node.length() == Edge.MONEY.length() ? "$" : node.substring(Edge.MONEY.length());
        }
        return node.startsWith("minecraft:") ? node.substring("minecraft:".length()) : node;
    }
}
