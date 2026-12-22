package com.sack.rpgroll.mobs.encounter;

import com.sack.rpgroll.common.content.RPGContent;

import java.util.Set;

/**
 * Un altar de {@code encounters/} y la pelea que abre.
 *
 * @param icon                 ítem que lo representa en /altares; de fábrica, el bloque central
 * @param center               bloque que se pulsa; {@code corners}, los cuatro en diagonal a la misma altura
 * @param offeringItem         ítem vanilla o de RPGRoll-Items que se gasta
 * @param biomes               en minúsculas y sin {@code minecraft:}; vacío = cualquiera, igual que {@code regions}
 * @param minY                 {@code null} = sin límite, igual que {@code maxY}
 * @param healthPerExtraPlayer 0.6 = +60 % de vida por cada jugador de más
 * @param minContribution      % de la vida del jefe que hay que quitarle para cobrar
 * @param allowProtected       vale en terrenos de {@code respect-land}
 */
public record EncounterDefinition(String id, String mobId, String icon, String center, String corners, String offeringItem,
        int offeringAmount, Set<String> biomes, Integer minY, Integer maxY, Time time, Set<String> regions, double radius,
        int minOpenHeight, String borderParticle, double healthPerExtraPlayer, long playerCooldownMillis, double minContribution,
        boolean allowProtected) implements RPGContent {

    public enum Time {
        ANY, DAY, NIGHT
    }

    public EncounterDefinition {
        biomes = Set.copyOf(biomes);
        regions = Set.copyOf(regions);
    }

}
