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

    /** Lo que trae quien cocina, sin la suerte. @param level y rank de 0 a 1 */
    public static double hand(double level, double rank) {
        return level * LEVEL + rank * MASTERY;
    }

    /** De 0 a 1: el peor de su tipo vale 0,2 y el mejor, 1. Sin utensilio, o si solo hay uno de su tipo, 0,6. */
    public static double tool(ContentRegistry content, CookItem utensil) {
        List<CookItem> kinds = utensil == null ? List.of() : content.items().stream().filter(i -> utensil.utensil().equals(i.utensil()))
                .sorted(Comparator.comparingDouble(CookItem::speed)).toList();
        return kinds.size() < 2 ? NO_TOOL : WORST_TOOL + (1 - WORST_TOOL) * kinds.indexOf(utensil) / (kinds.size() - 1);
    }
}
