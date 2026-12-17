package com.sack.rpgroll.mobs.overhaul.loot;

import com.sack.rpgroll.common.content.RPGContent;
import com.sack.rpgroll.mobs.core.MobLootEntry;

import java.util.List;

/**
 * Tabla de botín de {@code loot-tables/*.yml}, con las entradas de
 * siempre. {@code requirePlayerKill}: solo si mata un jugador.
 * {@code allowSpawner}: también para criaturas de spawner (por defecto no).
 * {@code fallbacks}: id de Items → {@code Material} vanilla a soltar si
 * RPGRoll-Items no tiene ese id (con nombre de {@code overhaul.material.<id>.name}).
 */
public record LootTable(String id, List<MobLootEntry> entries, boolean requirePlayerKill, boolean allowSpawner,
        java.util.Map<String, String> fallbacks) implements RPGContent {

    public LootTable(String id, List<MobLootEntry> entries, boolean requirePlayerKill, boolean allowSpawner) {
        this(id, entries, requirePlayerKill, allowSpawner, java.util.Map.of());
    }

    public LootTable {
        entries = entries == null ? List.of() : List.copyOf(entries);
        fallbacks = fallbacks == null ? java.util.Map.of() : java.util.Map.copyOf(fallbacks);
    }

}
