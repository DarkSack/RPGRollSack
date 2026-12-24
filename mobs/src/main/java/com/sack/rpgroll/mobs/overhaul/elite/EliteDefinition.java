package com.sack.rpgroll.mobs.overhaul.elite;

import com.sack.rpgroll.common.content.RPGContent;
import com.sack.rpgroll.mobs.overhaul.variant.StatPlan;
import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;

import java.util.Map;
import java.util.Set;

/**
 * Un modificador de élite ({@code elites/*.yml}). {@code behavior} es una variante sin registrar, {@code elite:<id>},
 * con sus habilidades, rasgos y resistencias: así usa los mismos motores que las variantes.
 *
 * @param add            se suma al atributo
 * @param multipliers    multiplica el atributo
 * @param damage         multiplica todo golpe suyo
 * @param healsPerSecond lo que cura; solo sirve para calcular cuánto aguanta
 * @param aiProfile      cómo pelea quien lo lleva, de {@code ai/}; {@code null}, como ya lo hiciera
 */
public record EliteDefinition(String id, String name, double weight, Set<String> excludeEntities, boolean noModel,
        Map<String, Double> add, Map<String, Double> multipliers, double damage, double healsPerSecond,
        String particle, VariantDefinition behavior, String aiProfile) implements RPGContent {

    public EliteDefinition {
        excludeEntities = Set.copyOf(excludeEntities);
        add = Map.copyOf(add);
        multipliers = Map.copyOf(multipliers);
    }

    /** @param modeled la criatura es una variante con modelo 3D */
    public boolean allows(String entityType, boolean modeled) {
        return !excludeEntities.contains(entityType) && !(noModel && modeled);
    }

    /** Lo que suma a un atributo. */
    public double added(String attribute) {
        return of(add, attribute, 0);
    }

    /** Por cuánto lo multiplica. */
    public double multiplied(String attribute) {
        return of(multipliers, attribute, 1);
    }

    private static double of(Map<String, Double> stats, String attribute, double missing) {
        return stats.entrySet().stream().filter(stat -> StatPlan.attribute(stat.getKey()).equals(attribute))
                .map(Map.Entry::getValue).findFirst().orElse(missing);
    }

    /** De 0 a 1, contra un golpe cuerpo a cuerpo. */
    static double meleeResistance(Map<String, Double> resistances) {
        return Math.min(1, resistances.getOrDefault("entity_attack", 0.0) / 100);
    }

    /** Segundos que aguantaría una criatura con esa vida y esa armadura si solo llevara este. */
    public double seconds(double health, double armor, EliteRules.Limits limits) {
        return Endurance.seconds((health + added("MAX_HEALTH")) * multiplied("MAX_HEALTH"),
                (armor + added("ARMOR")) * multiplied("ARMOR"), added("ARMOR_TOUGHNESS"),
                meleeResistance(behavior.resistances()) * 100, healsPerSecond, limits);
    }

}
