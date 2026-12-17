package com.sack.rpgroll.dungeons.natural;

import com.sack.rpgroll.common.content.ContentParser;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition.Avoid;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition.Placement;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition.PlacementType;
import com.sack.rpgroll.dungeons.natural.NaturalDefinition.Terrain;
import com.sack.rpgroll.util.DurationParser;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Lee {@code naturals/<id>.yml}. Lo que impide escribirla en el datapack lo decide {@link NaturalValidator}. */
public final class NaturalParser implements ContentParser<NaturalDefinition> {

    static final int DEFAULT_SPACING = 32;
    static final int MAX_SPACING = 4096;
    static final int DEFAULT_MIN_Y = 0;
    static final int DEFAULT_MAX_Y = 60;

    /** Salt estable a partir del id: el mismo id da siempre las mismas ruinas con la misma semilla. */
    public static int defaultSalt(String id) {
        return Math.floorMod(("rpgroll_dungeons:" + id).hashCode(), Integer.MAX_VALUE);
    }

    @Override
    public NaturalDefinition parse(YamlConfiguration config) {

        String id = required(config, "id");
        String structure = required(config, "structure");

        int spacing = clamp(config.getInt("spacing", DEFAULT_SPACING), 1, MAX_SPACING);
        int separation = clamp(config.getInt("separation", spacing / 2), 0, MAX_SPACING);
        int salt = config.getInt("salt", 0);
        if (salt <= 0) {
            salt = defaultSalt(id);
        }

        Placement placement = parsePlacement(config.getConfigurationSection("placement"));
        Terrain terrain = parseTerrain(config.getString("terrain"),
                placement.type() == PlacementType.SURFACE ? Terrain.BEARD_THIN : Terrain.BURY);

        return new NaturalDefinition(id, config.getBoolean("enabled", true), config.getString("display-name", id),
                structure, List.copyOf(config.getStringList("biomes")), spacing, separation, salt, placement, terrain,
                parseAvoid(config.getConfigurationSection("avoid")), parseGuardians(config.getMapList("guardians")),
                blankToNull(config.getString("loot-table")), parseRespawn(config.getString("respawn")));
    }

    private static String required(YamlConfiguration config, String key) {
        String value = config.getString(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("archivo sin campo obligatorio '" + key + "'");
        }
        return value.trim();
    }

    private static Placement parsePlacement(ConfigurationSection section) {

        if (section == null) {
            return new Placement(PlacementType.SURFACE, 0, DEFAULT_MIN_Y, DEFAULT_MAX_Y);
        }

        String type = section.getString("type", "surface").trim().toLowerCase(Locale.ROOT);
        PlacementType placementType = type.equals("fixed-height") ? PlacementType.FIXED_HEIGHT : PlacementType.SURFACE;
        return new Placement(placementType, Math.max(0, section.getInt("sink", 0)),
                section.getInt("min-y", DEFAULT_MIN_Y), section.getInt("max-y", DEFAULT_MAX_Y));
    }

    private static Terrain parseTerrain(String raw, Terrain fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Terrain.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    private static Avoid parseAvoid(ConfigurationSection section) {
        if (section == null) {
            return null;
        }
        String set = blankToNull(section.getString("structure-set"));
        return set == null ? null : new Avoid(set, clamp(section.getInt("chunks", 1), 1, 16));
    }

    private static List<GuardianSpec> parseGuardians(List<Map<?, ?>> raw) {

        List<GuardianSpec> guardians = new ArrayList<>();

        for (Map<?, ?> entry : raw) {
            String mob = text(entry.get("mob"));
            String entity = text(entry.get("entity"));
            if (mob == null && entity == null) {
                continue;
            }
            int amount = entry.get("amount") instanceof Number number ? Math.max(1, number.intValue()) : 1;
            guardians.add(new GuardianSpec(mob, mob == null ? entity : null, text(entry.get("fallback")), amount,
                    Boolean.TRUE.equals(entry.get("burns-in-day"))));
        }

        return List.copyOf(guardians);
    }

    private static long parseRespawn(String raw) {
        if (raw == null || raw.isBlank() || raw.trim().equalsIgnoreCase("never")) {
            return -1;
        }
        long millis = DurationParser.parseMillis(raw);
        return millis <= 0 ? -1 : millis;
    }

    private static String text(Object value) {
        return value == null ? null : blankToNull(value.toString());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
