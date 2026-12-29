package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.Quality;
import com.sack.rpgroll.cooking.registry.ContentRegistry;

import java.util.Comparator;
import java.util.List;

/** De qué calidad sale una tanda: 45 % los ingredientes, 25 % el nivel, 15 % el utensilio y 15 % la maestría del plato. */
public final class QualityMath {

    public static final int INGREDIENTS = 45;
    public static final int LEVEL = 25;
    public static final int TOOL = 15;
    public static final int MASTERY = 15;
    /** Lo más que quita o pone la suerte. */
    public static final double LUCK = 5;
    private static final double NO_TOOL = 0.6;
    private static final double WORST_TOOL = 0.2;

    /**
     * Lo que pone quien cocina.
     *
     * @param level de 0 a 1
     * @param rank  su maestría en ese plato, de 0 a 1
     * @param extra puntos de su especialidad
     */
    public record Skill(double level, double rank, double extra) {

        public static final Skill NONE = new Skill(0, 0, 0);

        /** Sin la suerte. */
        public double points() {
            return level * LEVEL + rank * MASTERY + extra;
        }
    }

    /**
     * De dónde saldrían los puntos de una tanda.
     *
     * @param ingredients la media de lo que valen, de 0 a 100
     * @param tool        de 0 a 1
     */
    public record Guess(double ingredients, double tool, Skill skill) {

        public Quality worst() {
            return quality(ingredients, tool, skill.points() - LUCK);
        }

        public Quality best() {
            return quality(ingredients, tool, skill.points() + LUCK);
        }
    }

    private QualityMath() {
    }

    /**
     * @param ingredients la media de lo que valen, de 0 a 100
     * @param tool        de 0 a 1
     * @param hand        los puntos que trae quien cocina
     */
    public static Quality quality(double ingredients, double tool, double hand) {
        return Quality.of(ingredients * INGREDIENTS / 100 + tool * TOOL + hand);
    }

    /** De 0 a 1: el peor de su tipo vale 0,2 y el mejor, 1. Sin utensilio, o si solo hay uno de su tipo, 0,6. */
    public static double tool(ContentRegistry content, CookItem utensil) {
        List<CookItem> kinds = utensil == null ? List.of() : content.items().stream().filter(i -> utensil.utensil().equals(i.utensil()))
                .sorted(Comparator.comparingDouble(CookItem::speed)).toList();
        return kinds.size() < 2 ? NO_TOOL : WORST_TOOL + (1 - WORST_TOOL) * kinds.indexOf(utensil) / (kinds.size() - 1);
    }
}
