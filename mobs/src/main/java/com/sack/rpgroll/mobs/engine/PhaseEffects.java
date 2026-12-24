package com.sack.rpgroll.mobs.engine;

import com.sack.rpgroll.mobs.core.MobPhase;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * Traduce los {@code stat-multipliers} de una fase a atributos de Bukkit
 * (por nombre, sin tocar Bukkit para poder probarlo) y decide el avance de
 * fase. Una fase solo avanza: curarse no devuelve al jefe a la anterior.
 */
public final class PhaseEffects {

    private static final Map<String, String> ATTRIBUTES = Map.of(
            "health", "MAX_HEALTH",
            "speed", "MOVEMENT_SPEED",
            "armor", "ARMOR",
            "knockback_resistance", "KNOCKBACK_RESISTANCE");

    private PhaseEffects() {
    }

    /** Multiplicadores por nombre de atributo de Bukkit; claves desconocidas y {@code damage} fuera. */
    public static Map<String, Double> attributeMultipliers(Map<String, Double> statMultipliers) {

        Map<String, Double> result = new LinkedHashMap<>();

        if (statMultipliers == null) {
            return result;
        }

        statMultipliers.forEach((key, value) -> {
            String attribute = ATTRIBUTES.get(key.toLowerCase(Locale.ROOT));
            if (attribute != null && value != null) {
                result.put(attribute, value);
            }
        });

        return result;
    }

    /** Multiplicador del daño del propio ataque del mob; 1.0 si la fase no lo toca. */
    public static double damageMultiplier(Map<String, Double> statMultipliers) {

        if (statMultipliers == null) {
            return 1.0;
        }

        Double value = statMultipliers.get("damage");
        return value == null ? 1.0 : value;
    }

    /**
     * Índices de las fases por las que ya pasó un mob cuya fase guardada es
     * {@code current}, de la primera a la actual. Vacío si no tenía fase o si
     * el índice ya no existe en la definición.
     */
    public static List<Integer> reached(List<Double> thresholds, int current) {

        if (current < 0 || current >= thresholds.size()) {
            return List.of();
        }

        return IntStream.range(0, thresholds.size()).boxed()
                .filter(i -> thresholds.get(i) >= thresholds.get(current))
                .sorted(Comparator.comparing((Integer i) -> thresholds.get(i)).reversed())
                .toList();
    }

    /** El modelo que le toca: el de la última fase alcanzada que trae uno y se puede poner; si no, el suyo. */
    public static String model(String own, List<MobPhase> phases, int current, Predicate<String> shows) {
        return reached(phases.stream().map(MobPhase::healthThresholdPercent).toList(), current).reversed().stream()
                .map(i -> phases.get(i).model()).filter(model -> model != null && shows.test(model))
                .findFirst().orElse(own);
    }

    /** Rango de fase siguiente: nunca baja. {@code -1} = sin fase. */
    public static int nextPhase(int current, int candidate) {
        return Math.max(current, candidate);
    }

}
