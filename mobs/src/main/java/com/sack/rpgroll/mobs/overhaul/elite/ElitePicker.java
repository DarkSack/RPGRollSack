package com.sack.rpgroll.mobs.overhaul.elite;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;

/** Sortea los modificadores de una élite: por peso y sin repetir. */
public final class ElitePicker {

    private ElitePicker() {
    }

    /**
     * Si uno completa un grupo de {@code forbidden} o no pasa {@code fits}, prueba con otro.
     *
     * @param fits si la criatura admite esa lista entera
     * @return hasta {@code count}; menos si no caben más
     */
    public static List<EliteDefinition> pick(List<EliteDefinition> pool, int count, List<Set<String>> forbidden,
            Predicate<List<EliteDefinition>> fits, DoubleSupplier random) {

        List<EliteDefinition> left = new ArrayList<>(pool);
        left.removeIf(elite -> elite.weight() <= 0);
        List<EliteDefinition> chosen = new ArrayList<>();

        while (chosen.size() < count && !left.isEmpty()) {
            chosen.add(draw(left, random));
            if (together(chosen, forbidden) || !fits.test(List.copyOf(chosen))) {
                chosen.removeLast();
            }
        }
        return List.copyOf(chosen);
    }

    /** Saca uno de la lista. */
    private static EliteDefinition draw(List<EliteDefinition> left, DoubleSupplier random) {
        double roll = random.getAsDouble() * left.stream().mapToDouble(EliteDefinition::weight).sum();
        for (int i = 0; i < left.size(); i++) {
            roll -= left.get(i).weight();
            if (roll < 0) {
                return left.remove(i);
            }
        }
        return left.removeLast();
    }

    private static boolean together(List<EliteDefinition> chosen, List<Set<String>> forbidden) {
        Set<String> ids = new HashSet<>();
        chosen.forEach(elite -> ids.add(elite.id()));
        return forbidden.stream().anyMatch(ids::containsAll);
    }

}
