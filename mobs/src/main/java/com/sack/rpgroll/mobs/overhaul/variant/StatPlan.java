package com.sack.rpgroll.mobs.overhaul.variant;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * Traduce los stats de una variante a modificadores {@code rpgroll-mobs:variant}.
 * Un valor absoluto ({@code health: 24}) es {@code ADD_NUMBER} de la diferencia
 * con el valor vanilla; un multiplicador ({@code movement: 1.05}) es
 * {@code MULTIPLY_SCALAR_1} de {@code valor − 1}; con los dos, un solo
 * {@code ADD_NUMBER} (la clave es la misma). Así rarezas, tamaño y dificultad
 * se suman encima y la variante se puede quitar.
 */
public final class StatPlan {

    public static final String OP_ADD = "ADD_NUMBER";
    public static final String OP_MULTIPLY = "MULTIPLY_SCALAR_1";

    /** Nombres cortos; cualquier otra estadística se busca por el nombre de su atributo de Minecraft. */
    private static final Map<String, String> SHORT_NAMES = Map.of("health", "MAX_HEALTH", "damage", "ATTACK_DAMAGE",
            "movement", "MOVEMENT_SPEED");

    /** Ajustes de explosión que van en {@code stats} y no son un atributo: los lee TraitEngine. */
    public static final Set<String> EXPLOSION = Set.of("explosion_radius", "block_damage");

    private StatPlan() {
    }

    /** Estadística → atributo, de lo que la variante cambia. */
    public static Map<String, String> attributes(VariantDefinition variant) {
        Map<String, String> attributes = new TreeMap<>();
        Stream.concat(variant.stats().keySet().stream(), variant.multipliers().keySet().stream())
                .filter(stat -> !EXPLOSION.contains(stat))
                .forEach(stat -> attributes.put(stat, attribute(stat)));
        return attributes;
    }

    public static String attribute(String stat) {
        return SHORT_NAMES.getOrDefault(stat, stat.toUpperCase(Locale.ROOT));
    }

    /**
     * @param vanillaBase valor base actual de cada atributo que la entidad tiene
     *                    (los que falten se saltan: un creeper no tiene ATTACK_DAMAGE)
     */
    public static List<StatChange> compute(Map<String, Double> vanillaBase, VariantDefinition variant) {

        List<StatChange> changes = new ArrayList<>();

        attributes(variant).forEach((stat, attribute) -> {

            Double base = vanillaBase.get(attribute);
            if (base == null) {
                return;
            }

            Double absolute = variant.stats().get(stat);
            double multiplier = variant.multipliers().getOrDefault(stat, 1.0);

            if (absolute != null) {
                if (absolute * multiplier != base) {
                    changes.add(new StatChange(attribute, OP_ADD, absolute * multiplier - base));
                }
            } else if (multiplier != 1.0) {
                changes.add(new StatChange(attribute, OP_MULTIPLY, multiplier - 1.0));
            }
        });

        return changes;
    }

}
