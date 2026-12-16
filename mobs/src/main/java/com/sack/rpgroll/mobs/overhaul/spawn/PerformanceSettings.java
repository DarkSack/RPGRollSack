package com.sack.rpgroll.mobs.overhaul.spawn;

import org.bukkit.configuration.ConfigurationSection;

/**
 * Límites de {@code performance.yml}: topes de variantes vivas por chunk,
 * por jugador cercano, por familia y mundo y por mundo; radio en que una
 * variante «está activa»; criaturas que el ticker procesa por pasada; y
 * modelos FMM cerca de un jugador.
 */
public record PerformanceSettings(int perChunk, int perPlayer, int perFamilyPerWorld, int perWorld,
        int activeRadius, int maxMobsPerTick, int maxModeledNearPlayer) {

    public static final PerformanceSettings DEFAULTS = new PerformanceSettings(2, 12, 120, 400, 48, 40, 12);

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
                section.getInt("max-modeled-near-player", DEFAULTS.maxModeledNearPlayer()));
    }

}
