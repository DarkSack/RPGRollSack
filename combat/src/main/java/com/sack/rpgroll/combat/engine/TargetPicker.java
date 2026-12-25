package com.sack.rpgroll.combat.engine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** De todos los que están dentro del golpe, a quién le da y en qué orden. */
public final class TargetPicker {

    /** {@code GRAZED}: solo toca el margen que se añade a su caja. */
    public enum Aim { DIRECT, GRAZED, NONE }

    /**
     * @param aim      si la mira está encima
     * @param hostile  cuenta como objetivo aunque no se le apunte
     * @param distance bloques hasta el atacante
     * @param angle    grados respecto a la mira
     */
    public record Candidate<T>(T target, Aim aim, boolean hostile, double distance, double angle) {
    }

    private TargetPicker() {
    }

    /**
     * El primero es el objetivo principal: el que está bajo la mira o, si no hay, el más cercano a ella. Los demás
     * van por distancia. Con {@code hostileOnly}, a quien no es hostile solo se le da si es el que está bajo la mira.
     */
    public static <T> List<T> pick(List<Candidate<T>> candidates, boolean hostileOnly, int max) {

        Candidate<T> aimed = candidates.stream().filter(c -> c.aim() != Aim.NONE)
                .min(Comparator.<Candidate<T>, Aim>comparing(Candidate::aim).thenComparingDouble(Candidate::distance)).orElse(null);

        List<Candidate<T>> rest = new ArrayList<>(candidates.stream()
                .filter(c -> c != aimed && (c.hostile() || !hostileOnly))
                .sorted(Comparator.comparingDouble(Candidate::distance)).toList());

        Candidate<T> main = aimed != null ? aimed
                : rest.stream().min(Comparator.comparingDouble(Candidate::angle)).orElse(null);
        if (main == null) {
            return List.of();
        }
        rest.remove(main);
        rest.addFirst(main);
        return rest.stream().limit(max).map(Candidate::target).toList();
    }
}
