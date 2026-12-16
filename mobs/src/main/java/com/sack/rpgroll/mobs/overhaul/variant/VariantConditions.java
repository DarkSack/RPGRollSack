package com.sack.rpgroll.mobs.overhaul.variant;

import java.util.List;

/**
 * Dónde y cuándo puede aparecer una variante. Lista vacía, {@code -1} o
 * {@code null} = sin restricción. Las horas son de reloj de Minecraft
 * (0-23, con 6 = amanecer) y un rango puede cruzar la medianoche ("19-6").
 */
public record VariantConditions(
        List<String> worlds,
        List<String> environments,
        List<String> biomes,
        int minY,
        int maxY,
        double minTemperature,
        double maxTemperature,
        int hourMin,
        int hourMax,
        List<Integer> moonPhases,
        String weather,
        List<String> difficulties,
        List<String> regions,
        List<String> structures,
        List<String> requiredTags,
        List<String> forbiddenTags,
        Boolean seesSky,
        List<String> nearbyBlocks,
        int minPlayerLevel,
        int maxPlayerLevel) {

    public VariantConditions {
        worlds = copy(worlds);
        environments = copy(environments);
        biomes = copy(biomes);
        moonPhases = moonPhases == null ? List.of() : List.copyOf(moonPhases);
        difficulties = copy(difficulties);
        regions = copy(regions);
        structures = copy(structures);
        requiredTags = copy(requiredTags);
        forbiddenTags = copy(forbiddenTags);
        nearbyBlocks = copy(nearbyBlocks);
    }

    public static VariantConditions none() {
        return new VariantConditions(null, null, null, Integer.MIN_VALUE, Integer.MAX_VALUE,
                Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, -1, -1, null, null, null, null, null, null, null,
                null, null, -1, -1);
    }

    public boolean hasHourRange() {
        return hourMin >= 0 && hourMax >= 0;
    }

    private static List<String> copy(List<String> list) {
        return list == null ? List.of() : List.copyOf(list);
    }

}
