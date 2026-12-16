package com.sack.rpgroll.mobs.overhaul.variant;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Traduce los stats de una variante a modificadores {@code rpgroll-mobs:variant}.
 * Un valor absoluto ({@code health: 24}) es {@code ADD_NUMBER} de la diferencia
 * con el valor vanilla; un multiplicador ({@code movement: 1.05}) es
 * {@code MULTIPLY_SCALAR_1} de {@code valor − 1}. Así rarezas, tamaño y
 * dificultad se suman encima y la variante se puede quitar.
 */
public final class StatPlan {

    public static final String OP_ADD = "ADD_NUMBER";
    public static final String OP_MULTIPLY = "MULTIPLY_SCALAR_1";

    private static final Map<String, String> ATTRIBUTES = new LinkedHashMap<>();

    static {
        ATTRIBUTES.put("health", "MAX_HEALTH");
        ATTRIBUTES.put("damage", "ATTACK_DAMAGE");
        ATTRIBUTES.put("armor", "ARMOR");
        ATTRIBUTES.put("knockback_resistance", "KNOCKBACK_RESISTANCE");
        ATTRIBUTES.put("follow_range", "FOLLOW_RANGE");
        ATTRIBUTES.put("scale", "SCALE");
        ATTRIBUTES.put("movement", "MOVEMENT_SPEED");
    }

    private StatPlan() {
    }

    /**
     * @param vanillaBase valor base actual de cada atributo que la entidad tiene
     *                    (los que falten se saltan: un creeper no tiene ATTACK_DAMAGE)
     */
    public static List<StatChange> compute(Map<String, Double> vanillaBase, VariantDefinition variant) {

        List<StatChange> changes = new ArrayList<>();

        variant.stats().forEach((stat, value) -> {
            String attribute = ATTRIBUTES.get(stat);
            Double base = attribute == null ? null : vanillaBase.get(attribute);
            if (base != null && value != null && value - base != 0) {
                changes.add(new StatChange(attribute, OP_ADD, value - base));
            }
        });

        variant.multipliers().forEach((stat, value) -> {
            String attribute = ATTRIBUTES.get(stat);
            if (attribute != null && vanillaBase.containsKey(attribute) && value != null && value != 1.0) {
                changes.add(new StatChange(attribute, OP_MULTIPLY, value - 1.0));
            }
        });

        return changes;
    }

    /** Atributos de los que quitar {@code rpgroll-mobs:variant} al retirar una variante. */
    public static List<String> cleanup() {
        return List.copyOf(ATTRIBUTES.values());
    }

}
