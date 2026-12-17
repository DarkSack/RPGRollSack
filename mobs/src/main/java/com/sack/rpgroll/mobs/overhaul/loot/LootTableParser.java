package com.sack.rpgroll.mobs.overhaul.loot;

import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.mobs.core.MobParser;

import org.bukkit.configuration.file.YamlConfiguration;

/** Lee un YAML de {@code loot-tables/}: {@code id}, {@code entries} (sintaxis de {@code loot:} de un mob). */
public class LootTableParser implements ContentParser<LootTable> {

    private final MobParser mobParser = new MobParser();

    @Override
    public LootTable parse(YamlConfiguration config) {

        String id = config.getString("id");
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("tabla de botín sin campo obligatorio 'id'");
        }

        java.util.Map<String, String> fallbacks = new java.util.HashMap<>();
        for (Object raw : config.getList("entries", java.util.List.of())) {
            if (raw instanceof java.util.Map<?, ?> map && map.get("reference") != null && map.get("fallback") != null) {
                fallbacks.put(map.get("reference").toString(), map.get("fallback").toString());
            }
        }

        return new LootTable(id, mobParser.parseLoot(config.getList("entries")),
                config.getBoolean("require-player-kill", false), config.getBoolean("allow-spawner", false),
                fallbacks);
    }

}
