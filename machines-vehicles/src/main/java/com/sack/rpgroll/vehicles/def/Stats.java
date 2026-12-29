package com.sack.rpgroll.vehicles.def;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Lo que suman entre todos los módulos puestos. Los del impulso no cuentan aquí: solo actúan mientras se usa.
 */
public record Stats(Map<String, Double> sums, Map<String, Double> products) {
    /** Cómo se juntan y cómo se enseñan. {@code PART} es una fracción que suma (0,25 = 25 %) y {@code FLAG}, un sí o no. */
    public enum Kind { MUL, SUM, PART, FLAG }

    /** Todas las que se pueden poner en un módulo, en el orden en que se enseñan. */
    public static final Map<String, Kind> KEYS = new LinkedHashMap<>();
    static {
        for (String k : new String[] {"hardness", "rate", "reach", "slots", "battery", "solar", "burn", "cooling", "light", "beam", "drain", "scan",
                "scan-energy", "scan-detail", "torches", "smelt", "ram", "step", "fortune", "tank", "feed", "outlet", "suction"}) KEYS.put(k, Kind.SUM);
        for (String k : new String[] {"speed", "offroad", "acceleration", "turn", "work-speed", "drive-energy", "dig-rate", "dig-energy", "heat"}) KEYS.put(k, Kind.MUL);
        KEYS.put("armor", Kind.PART);
        for (String k : new String[] {"in-place", "silk", "trash", "beep"}) KEYS.put(k, Kind.FLAG);
    }

    public static Stats of(Collection<ModuleDef> modules) {
        Map<String, Double> sums = new HashMap<>(), products = new HashMap<>();
        for (ModuleDef m : modules) {
            if (m.slot() == SlotType.BOOST) continue;
            m.stats().forEach((k, v) -> {
                sums.merge(k, v, Double::sum);
                products.merge(k, v, (a, b) -> a * b);
            });
        }
        return new Stats(sums, products);
    }

    public double sum(String key) { return sums.getOrDefault(key, 0.0); }
    public double mul(String key) { return products.getOrDefault(key, 1.0); }
    public boolean has(String key) { return sum(key) > 0; }
}
