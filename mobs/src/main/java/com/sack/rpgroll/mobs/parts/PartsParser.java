package com.sack.rpgroll.mobs.parts;

import com.sack.rpgroll.mobs.attack.AttackParser;
import com.sack.rpgroll.mobs.parts.PartDefinition.Follow;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Lee y escribe {@code parts:}. */
public final class PartsParser {

    /** Cada parte es una criatura más en el mundo. */
    public static final int MOST = 12;

    private PartsParser() {
    }

    public static List<PartDefinition> parse(ConfigurationSection section) {

        List<PartDefinition> parts = new ArrayList<>();
        if (section == null) {
            return parts;
        }
        int left = MOST;
        for (String id : section.getKeys(false)) {
            ConfigurationSection yaml = section.getConfigurationSection(id);
            PartDefinition part = yaml == null ? null : part(id, yaml);
            if (part == null || part.count() == 0 || left == 0) {
                continue;
            }
            part = part.count() > left ? part.count(left) : part;
            left -= part.count();
            parts.add(part);
        }
        return parts;
    }

    private static PartDefinition part(String id, ConfigurationSection yaml) {
        String follow = yaml.getString("follow", "CHAIN").trim().toUpperCase(Locale.ROOT);
        if (!follow.equals("CHAIN") && !follow.equals("FIXED")) {
            throw new IllegalArgumentException("parte '" + id + "': follow '" + follow + "' no es CHAIN ni FIXED");
        }
        return new PartDefinition(id, yaml.getString("model"), yaml.getInt("count", 1), Follow.valueOf(follow),
                yaml.getDouble("spacing", 1.5), points(id, yaml.getList("at", List.of())), yaml.getDouble("damage", 1),
                yaml.getDouble("health", 0), yaml.getBoolean("armor", false),
                AttackParser.millis(yaml.getString("respawn"), 40_000), yaml.getDouble("scale", 1));
    }

    private static List<Vector> points(String id, List<?> raw) {
        List<Vector> points = new ArrayList<>();
        for (Object entry : raw) {
            if (!(entry instanceof List<?> xyz) || xyz.size() != 3 || !xyz.stream().allMatch(Number.class::isInstance)) {
                throw new IllegalArgumentException("parte '" + id + "': cada punto de 'at' son tres números [x, y, z]");
            }
            points.add(new Vector(((Number) xyz.get(0)).doubleValue(), ((Number) xyz.get(1)).doubleValue(),
                    ((Number) xyz.get(2)).doubleValue()));
        }
        return points;
    }

    /** Inverso de {@link #parse}. */
    public static Map<String, Object> toYaml(List<PartDefinition> parts) {
        Map<String, Object> all = new LinkedHashMap<>();
        for (PartDefinition part : parts) {
            Map<String, Object> yaml = new LinkedHashMap<>();
            if (part.model() != null) {
                yaml.put("model", part.model());
            }
            yaml.put("follow", part.follow().name());
            if (part.follow() == Follow.CHAIN) {
                yaml.put("count", part.count());
                yaml.put("spacing", part.spacing());
            } else {
                yaml.put("at", part.at().stream().map(p -> List.of(p.getX(), p.getY(), p.getZ())).toList());
            }
            yaml.put("damage", part.damage());
            if (part.health() > 0) {
                yaml.put("health", part.health());
                yaml.put("armor", part.armor());
                yaml.put("respawn", part.respawnMillis() + "ms");
            }
            yaml.put("scale", part.scale());
            all.put(part.id(), yaml);
        }
        return all;
    }

}
