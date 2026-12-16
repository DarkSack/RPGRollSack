package com.sack.rpgroll.mobs.overhaul.spawn;

import org.bukkit.configuration.ConfigurationSection;

/**
 * Límites de {@code performance.yml}: topes de variantes vivas por chunk,
 * por jugador cercano, por familia y mundo y por mundo; radio en que una
 * variante «está activa»; criaturas que el ticker procesa por pasada; y
 * modelos FMM cerca de un jugador. Y lo que limita el comportamiento: cada
 * cuánto salen las habilidades periódicas, intentos de una aparición extra,
 * distancia a la que cuenta el nivel de un jugador y radio máximo de una
 * explosión (1 = el de la vanilla).
 */
public record PerformanceSettings(int perChunk, int perPlayer, int perFamilyPerWorld, int perWorld,
        int activeRadius, int maxMobsPerTick, int maxModeledNearPlayer, double periodicEverySeconds,
        int extraSpawnTries, int playerLevelRange, double maxExplosionRadius) {

    public static final PerformanceSettings DEFAULTS = new PerformanceSettings(2, 12, 120, 400, 48, 40, 12);

    public PerformanceSettings(int perChunk, int perPlayer, int perFamilyPerWorld, int perWorld, int activeRadius,
            int maxMobsPerTick, int maxModeledNearPlayer) {
        this(perChunk, perPlayer, perFamilyPerWorld, perWorld, activeRadius, maxMobsPerTick, maxModeledNearPlayer,
                3, 8, 64, 1.0);
    }

    public static PerformanceSettings from(ConfigurationSection section) {

        if (section == null) {
            return DEFAULTS;
        }

        return new PerformanceSettings(
                section.getInt("caps.per-chunk", DEFAULTS.perChunk()),
                section.getInt("caps.per-player", DEFAULTS.perPlayer()),
                section.getInt("caps.per-family-per-world", DEFAULTS.perFamilyPerWorld()),
                section.getInt("caps.per-world", DEFAULTS.perWorld()),
                section.getInt("active-radius", DEFAULTS.activeRadius()),
                section.getInt("max-mobs-per-tick", DEFAULTS.maxMobsPerTick()),
                section.getInt("max-modeled-near-player", DEFAULTS.maxModeledNearPlayer()),
                section.getDouble("periodic-every-seconds", DEFAULTS.periodicEverySeconds()),
                section.getInt("extra-spawn-tries", DEFAULTS.extraSpawnTries()),
                section.getInt("player-level-range", DEFAULTS.playerLevelRange()),
                section.getDouble("max-explosion-radius", DEFAULTS.maxExplosionRadius()));
    }

}
