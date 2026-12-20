package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.common.content.ContentParser;

import org.bukkit.configuration.file.YamlConfiguration;

import java.util.List;
import java.util.Locale;

/** Lee un YAML de {@code spawn-rules/}. Obligatorios: {@code id} y {@code variant}. */
public class ExtraSpawnRuleParser implements ContentParser<ExtraSpawnRule> {

    /** Como los enemigos vanilla. */
    private static final int DISTANCE = 24;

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

        SpawnPlace place = place(config.getString("place"), id);
        List<Integer> group = group(config, id);
        String environment = config.getString("environment");

        return new ExtraSpawnRule(
                id,
                config.getString("world"),
                environment == null ? null : environment.trim().toUpperCase(Locale.ROOT),
                config.getStringList("biomes").stream().map(ExtraSpawnRuleParser::namespaced).toList(),
                config.getDouble("chance", 0),
                variant,
                config.getInt("radius", 16),
                config.getBoolean("enabled", true),
                place,
                group.getFirst(),
                group.getLast(),
                config.getInt("min-player-distance", place == null ? 0 : DISTANCE));
    }

    private static SpawnPlace place(String name, String id) {
        if (name == null) {
            return null;
        }
        try {
            return SpawnPlace.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("regla de aparición '" + id + "': place '" + name + "' no existe; vale "
                    + List.of(SpawnPlace.values()));
        }
    }

    /** {@code group: 3} o {@code group: [2, 4]}. */
    private static List<Integer> group(YamlConfiguration config, String id) {
        if (!config.isSet("group")) {
            return List.of(1);
        }
        List<Integer> group = config.isList("group") ? config.getIntegerList("group")
                : List.of(config.getInt("group"));
        if (group.isEmpty() || group.getFirst() < 1 || group.getLast() < group.getFirst()) {
            throw new IllegalArgumentException("regla de aparición '" + id
                    + "': group tiene que ser un número o [mínimo, máximo], desde 1");
        }
        return group;
    }

    private static String namespaced(String biome) {
        String value = biome.trim().toLowerCase(Locale.ROOT);
        return value.contains(":") ? value : "minecraft:" + value;
    }

}
