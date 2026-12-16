package com.sack.rpgroll.mobs.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Definiciones con aparición natural agrupadas por tipo de entidad (M05):
 * cada spawn natural mira solo las de su tipo en vez de recorrerlas todas.
 * Se reconstruye al cargar, recargar o registrar por API.
 */
public final class DefinitionIndex {

    private volatile Map<String, List<MobDefinition>> natural = Map.of();

    public void rebuild(Collection<MobDefinition> definitions) {

        Map<String, List<MobDefinition>> byType = new HashMap<>();

        for (MobDefinition def : definitions) {
            if (def.spawnRules().naturalSpawn()) {
                byType.computeIfAbsent(def.model().baseEntityType().toUpperCase(Locale.ROOT),
                        key -> new ArrayList<>()).add(def);
            }
        }

        byType.replaceAll((key, list) -> List.copyOf(list));
        natural = Map.copyOf(byType);
    }

    public List<MobDefinition> naturalFor(String entityType) {
        return natural.getOrDefault(entityType.toUpperCase(Locale.ROOT), List.of());
    }

}
