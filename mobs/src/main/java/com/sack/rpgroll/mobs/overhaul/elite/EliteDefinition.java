package com.sack.rpgroll.mobs.overhaul.elite;

import com.sack.rpgroll.common.content.RPGContent;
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
 */
public record EliteDefinition(String id, String name, double weight, Set<String> excludeEntities, boolean noModel,
        Map<String, Double> add, Map<String, Double> multipliers, double damage, double healsPerSecond,
        String particle, VariantDefinition behavior) implements RPGContent {

    public EliteDefinition {
        excludeEntities = Set.copyOf(excludeEntities);
        add = Map.copyOf(add);
        multipliers = Map.copyOf(multipliers);
    }

    /** @param modeled la criatura es una variante con modelo 3D */
    public boolean allows(String entityType, boolean modeled) {
        return !excludeEntities.contains(entityType) && !(noModel && modeled);
    }

}
