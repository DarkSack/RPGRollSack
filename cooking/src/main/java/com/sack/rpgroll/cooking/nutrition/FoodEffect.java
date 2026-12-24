package com.sack.rpgroll.cooking.nutrition;

import java.util.Map;
import java.util.Set;

/**
 * Lo que da un plato durante un rato.
 *
 * @param about      qué hace, por idioma
 * @param attributes atributo → fracción que suma ({@code 0.05} = 5 %)
 * @param potions    efecto de Minecraft → nivel, desde 1
 * @param exhaustion por cuánto se multiplica el cansancio
 * @param freezeProof si no se congela
 * @param stamina    la que da al tomarlo, con Extras
 * @param rpgeffects efecto de RPGRoll-Effects que se aplica además, o null
 */
public record FoodEffect(String id, Map<String, String> names, Map<String, String> about, int ticks, Map<String, Double> attributes,
        Map<String, Integer> potions, double exhaustion, boolean freezeProof, double stamina, String rpgeffects) {

    public static final Set<String> ATTRIBUTES = Set.of("mining_speed", "attack_speed", "attack_damage", "movement_speed");
    /** Los de Minecraft que tienen sentido en una comida. Los que dan vida o hambre no: harían de sobra la regeneración. */
    public static final Set<String> POTIONS = Set.of("speed", "haste", "strength", "jump_boost", "resistance", "fire_resistance",
            "water_breathing", "night_vision", "luck", "slow_falling", "conduit_power", "dolphins_grace", "invisibility", "regeneration",
            "absorption");

    public String name(String language) {
        return names.getOrDefault(language, names.getOrDefault("es", id));
    }

    public String about(String language) {
        return about.getOrDefault(language, about.getOrDefault("es", ""));
    }
}
