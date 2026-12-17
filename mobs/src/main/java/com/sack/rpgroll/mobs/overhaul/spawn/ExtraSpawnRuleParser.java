package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.common.content.ContentParser;

import org.bukkit.configuration.file.YamlConfiguration;

import java.util.Locale;

/** Lee un YAML de {@code spawn-rules/}. Obligatorios: {@code id} y {@code variant}. */
public class ExtraSpawnRuleParser implements ContentParser<ExtraSpawnRule> {

    @Override
    public ExtraSpawnRule parse(YamlConfiguration config) {

        String id = config.getString("id");
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("regla de aparición sin campo obligatorio 'id'");
        }

        String variant = config.getString("variant");
        if (variant == null || variant.isBlank()) {
            throw new IllegalArgumentException("regla de aparición '" + id + "' sin campo obligatorio 'variant'");
        }

        String environment = config.getString("environment");

        return new ExtraSpawnRule(
                id,
                config.getString("world"),
                environment == null ? null : environment.trim().toUpperCase(Locale.ROOT),
                config.getStringList("biomes").stream().map(ExtraSpawnRuleParser::namespaced).toList(),
                config.getDouble("chance", 0),
                variant,
                config.getInt("radius", 16),
                config.getBoolean("enabled", true));
    }

    private static String namespaced(String biome) {
        String value = biome.trim().toLowerCase(Locale.ROOT);
        return value.contains(":") ? value : "minecraft:" + value;
    }

}
