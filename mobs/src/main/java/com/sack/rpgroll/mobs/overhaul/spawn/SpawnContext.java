package com.sack.rpgroll.mobs.overhaul.spawn;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Todo lo que una condición de variante puede preguntar sobre el sitio de
 * aparición, ya resuelto y sin Bukkit. {@code structures} y
 * {@code blocksNearby} son perezosos: solo se calculan si el resto pasa.
 * {@code biome} y las etiquetas van con espacio de nombres
 * ({@code minecraft:swamp}); {@code playerLevel} -1 = desconocido.
 */
public record SpawnContext(
        String entityType,
        String reason,
        String world,
        String environment,
        String biome,
        Set<String> biomeTags,
        int y,
        double temperature,
        int hour,
        int moonPhase,
        String weather,
        String difficulty,
        Set<String> regions,
        Set<String> tags,
        boolean seesSky,
        int playerLevel,
        Supplier<Set<String>> structures,
        Predicate<List<String>> blocksNearby) {

    public SpawnContext {
        biomeTags = biomeTags == null ? Set.of() : biomeTags;
        regions = regions == null ? Set.of() : regions;
        tags = tags == null ? Set.of() : tags;
        structures = structures == null ? Set::of : structures;
        blocksNearby = blocksNearby == null ? blocks -> false : blocksNearby;
    }

}
