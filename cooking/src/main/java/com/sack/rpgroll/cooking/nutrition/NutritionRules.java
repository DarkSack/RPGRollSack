package com.sack.rpgroll.cooking.nutrition;

import com.sack.rpgroll.cooking.model.ItemRef;

import java.util.List;
import java.util.Map;

/**
 * Las cifras de {@code nutrition.yml}.
 *
 * @param start       con cuánto empieza cada barra
 * @param loss        lo que baja cada barra por punto de comida gastado
 * @param gain        lo que da un plato por punto de comida
 * @param vanillaGain lo que da la comida de Minecraft por punto de hambre
 * @param drink       hidratación de una bebida que no la dice
 * @param regeneration por cuánto se multiplica la vida que da estar saciado, con la dieta equilibrada
 * @param hunger      por cuánto se multiplica el cansancio, con la dieta equilibrada
 * @param speed       lo que suma al minado y al ataque la dieta excelente, y lo que resta la baja si hay castigos
 * @param streak      platos distintos entre los últimos 20 que alargan los efectos
 * @param duration    lo que alarga cada escalón
 * @param hearts      platos probados que dan medio corazón
 * @param raw         reparto de una unidad de cada materia prima
 * @param milk        reparto de una medida de leche
 * @param foods       comidas que no son de Cooking
 */
public record NutritionRules(double start, double loss, double gain, double vanillaGain, double drink, double low, double balanced,
        double excellent, double regeneration, double hunger, double speed, boolean penalties, List<Integer> streak, double duration,
        List<Integer> hearts, Map<ItemRef, Nutrients> raw, Nutrients milk, Map<ItemRef, Food> foods) {

    /** Las de fábrica, sin tablas. */
    public static final NutritionRules DEFAULT = new NutritionRules(30, 0.5, 3, 2, 30, 15, 40, 75, 1.15, 0.9, 0.05, false,
            List.of(8, 12, 16), 0.1, List.of(10, 25, 45, 70), Map.of(), Nutrients.ZERO, Map.of());

    /** @param hunger puntos de hambre que da; 0 en una bebida */
    public record Food(int hunger, Nutrients share) {
    }

    /** Cómo va la dieta. */
    public enum Level { LOW, NORMAL, BALANCED, EXCELLENT }

    /** @param ownHydration si la hidratación tiene barra propia y cuenta */
    public Level level(Nutrients bars, boolean ownHydration) {
        double least = Nutrient.FOOD.stream().mapToDouble(bars::get).min().orElse(0);
        if (ownHydration) {
            least = Math.min(least, bars.get(Nutrient.HYDRATION));
        }
        return least < low ? Level.LOW : least < balanced ? Level.NORMAL : least < excellent ? Level.BALANCED : Level.EXCELLENT;
    }
}
