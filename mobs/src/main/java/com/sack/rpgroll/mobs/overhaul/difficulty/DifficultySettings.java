package com.sack.rpgroll.mobs.overhaul.difficulty;

import org.bukkit.configuration.ConfigurationSection;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code difficulty.yml}.
 *
 * @param damageShare parte del factor que va al daño
 * @param dimensions  por {@code World.Environment}; {@code worlds}, por nombre, manda sobre ellas
 */
public record DifficultySettings(double min, double max, double damageShare, boolean experience,
        Map<String, Double> dimensions, Map<String, Double> worlds, Map<String, Double> regions, Group group) {

    /** Lo que suma el nivel de los jugadores a {@code radius} bloques. */
    public record Group(double radius, int fromLevel, int step, double perStep, double max) {
    }

    public static DifficultySettings from(ConfigurationSection file) {
        return new DifficultySettings(
                Math.max(0.1, file.getDouble("min", 0.75)), file.getDouble("max", 2.5),
                Math.max(0, file.getDouble("damage-share", 0.5)), file.getBoolean("experience", true),
                factors(file, "dimensions", Map.of("NORMAL", 1.0, "NETHER", 1.1, "THE_END", 1.2)),
                factors(file, "worlds", Map.of()), factors(file, "regions", Map.of()),
                new Group(file.getDouble("group.radius", 48), file.getInt("group.from-level", 10),
                        Math.max(1, file.getInt("group.step", 5)), file.getDouble("group.per-step", 0.10),
                        file.getDouble("group.max", 1.6)));
    }

    private static Map<String, Double> factors(ConfigurationSection file, String key, Map<String, Double> missing) {
        ConfigurationSection section = file.getConfigurationSection(key);
        if (section == null) {
            return missing;
        }
        // Con las claves de dentro: el nombre de un mundo puede llevar puntos.
        Map<String, Double> result = new HashMap<>();
        section.getValues(true).forEach((name, value) -> {
            if (value instanceof Number number) {
                result.put(name, number.doubleValue());
            }
        });
        return Map.copyOf(result);
    }

    /** Por la mediana de los niveles (de las dos centrales, la baja); sin nadie, 1. */
    public double group(List<Integer> levels) {
        if (levels.isEmpty()) {
            return 1;
        }
        int level = levels.stream().sorted().toList().get((levels.size() - 1) / 2);
        if (level < group.fromLevel()) {
            return 1;
        }
        int steps = (level - group.fromLevel()) / group.step() + 1;
        return Math.min(group.max(), 1 + steps * group.perStep());
    }

    /** El del mundo por su nombre o, si no está, el de su dimensión. */
    public double place(String world, String environment) {
        return worlds.getOrDefault(world, dimensions.getOrDefault(environment, 1.0));
    }

    /** @param region {@code null} fuera de toda región */
    public double factor(String world, String environment, Double region, List<Integer> levels) {
        double factor = place(world, environment) * (region == null ? 1 : region) * group(levels);
        return Math.max(min, Math.min(max, factor));
    }

    /** Multiplicador de daño para un factor. */
    public double damage(double factor) {
        return 1 + (factor - 1) * damageShare;
    }

}
