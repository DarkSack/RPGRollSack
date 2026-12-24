package com.sack.rpgroll.utilities.block;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Lo que saca un pescador: primero qué lista toca y después qué ítem de ella, por pesos.
 *
 * @param junk     probabilidad de basura, de 0 a 1
 * @param treasure probabilidad de tesoro; lo demás es pescado
 * @param fish     material → peso, en el orden del archivo
 */
public record LootTable(double junk, double treasure, Map<String, Integer> fish, Map<String, Integer> junkItems,
                        Map<String, Integer> treasureItems) {
    public LootTable {
        fish = ordered(fish);
        junkItems = ordered(junkItems);
        treasureItems = ordered(treasureItems);
    }

    /** El material que sale; {@code roll} y {@code pick}, en [0, 1). */
    public String draw(double roll, double pick) {
        Map<String, Integer> list = roll < junk ? junkItems : roll < junk + treasure ? treasureItems : fish;
        double left = pick * list.values().stream().mapToInt(Integer::intValue).sum();
        String last = null;
        for (Map.Entry<String, Integer> e : list.entrySet()) {
            last = e.getKey();
            left -= e.getValue();
            if (left < 0) break;
        }
        return last;
    }

    private static Map<String, Integer> ordered(Map<String, Integer> m) {
        return Collections.unmodifiableMap(new LinkedHashMap<>(m));
    }
}
