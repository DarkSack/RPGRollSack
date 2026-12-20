package com.sack.rpgroll.traders.registry;

import org.bukkit.configuration.ConfigurationSection;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * {@code spawn.yml}: lo común a todos los comerciantes que aparecen solos.
 *
 * @param campBoost por cuánto se multiplica {@code chance} con un campamento encendido a {@code campRadius} bloques
 */
public record SpawnSettings(boolean enabled, Duration checkEvery, double chance, int minDistance, int maxDistance,
                            int attempts, Duration defaultLifetime, Duration playerCooldown, int maxGlobal,
                            int maxPerWorld, int limitRadius, int maxInRadius, Map<String, Double> rarities,
                            int announceRadius, Effect appear, Effect leave, int campRadius, double campBoost) {

    /** Claves de Minecraft; vacías = nada. */
    public record Effect(String sound, String particle) {
    }

    private static final Map<String, Double> RARITIES =
            Map.of("common", 100.0, "uncommon", 40.0, "rare", 12.0, "epic", 3.0, "legendary", 1.0);

    public static SpawnSettings parse(ConfigurationSection c) {
        int a = Math.max(1, c.getInt("distance.min", 16));
        int b = Math.max(1, c.getInt("distance.max", 48));
        Map<String, Double> rarities = new LinkedHashMap<>();
        ConfigurationSection r = c.getConfigurationSection("rarities");
        if (r != null) {
            for (String key : r.getKeys(false)) {
                double w = r.getDouble(key);
                rarities.put(key.toLowerCase(Locale.ROOT), w > 0 && Double.isFinite(w) ? w : 0.0);
            }
        }
        double chance = c.getDouble("chance", 0.10);
        double boost = c.getDouble("camp.chance-multiplier", 2.0);
        return new SpawnSettings(c.getBoolean("enabled", true), duration(c, "check-every", "60s"),
                Double.isNaN(chance) ? 0 : Math.clamp(chance, 0, 1), Math.min(a, b), Math.max(a, b),
                Math.max(1, c.getInt("attempts", 12)), duration(c, "default-lifetime", "20m"),
                duration(c, "player-cooldown", "20m"), Math.max(0, c.getInt("limits.global", 20)),
                Math.max(0, c.getInt("limits.per-world", 8)), Math.max(0, c.getInt("limits.radius", 128)),
                Math.max(0, c.getInt("limits.in-radius", 1)), r == null ? RARITIES : Map.copyOf(rarities),
                Math.max(0, c.getInt("announce-radius", 48)), effect(c, "effects.appear"), effect(c, "effects.leave"),
                Math.clamp(c.getInt("camp.radius", 48), 0, 128), Double.isNaN(boost) ? 1 : Math.clamp(boost, 1, 10));
    }

    private static Effect effect(ConfigurationSection c, String path) {
        return new Effect(c.getString(path + ".sound", ""), c.getString(path + ".particle", ""));
    }

    private static Duration duration(ConfigurationSection c, String path, String fallback) {
        try {
            return TraderParser.duration(c.getString(path, fallback));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("spawn.yml: " + path + " " + e.getMessage(), e);
        }
    }
}
