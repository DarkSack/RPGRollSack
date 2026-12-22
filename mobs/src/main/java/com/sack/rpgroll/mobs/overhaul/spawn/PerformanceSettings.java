package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.mobs.overhaul.variant.VariantGroup;

import org.bukkit.configuration.ConfigurationSection;

import java.util.List;

/**
 * Límites de {@code performance.yml}: topes de variantes vivas por chunk,
 * por jugador cercano, por familia y mundo y por mundo; radio en que una
 * variante «está activa»; criaturas que el ticker procesa por pasada; y
 * modelos FMM cerca de un jugador. Y lo que limita el comportamiento: cada
 * cuánto salen las habilidades periódicas, intentos de una aparición extra,
 * distancia a la que cuenta el nivel de un jugador y radio máximo de una
 * explosión (1 = el de la vanilla). Y los plugins en cuyos terrenos no se tocan bloques.
 * {@code fauna}: los topes de los animales, aparte porque no desaparecen solos y dejarían sin sitio a los hostiles.
 * {@code originals}: los de las criaturas propias, que van siempre con modelo: nacen tantas como se pueden ver.
 * {@code elites}: los de las que llevan modificadores de élite.
 */
public record PerformanceSettings(int perChunk, int perPlayer, int perFamilyPerWorld, int perWorld,
        int activeRadius, int maxMobsPerTick, int maxModeledNearPlayer, double periodicEverySeconds,
        int extraSpawnTries, int playerLevelRange, double maxExplosionRadius, List<String> respectLand, Limits fauna,
        Limits originals, Limits elites) {

    /** Topes de un grupo de variantes. */
    public record Limits(int perChunk, int perPlayer, int perFamilyPerWorld, int perWorld, int maxModeledNearPlayer) {
    }

    private static final Limits FAUNA = new Limits(8, 24, 120, 400, 8);

    private static final Limits ORIGINALS = new Limits(4, 6, 40, 120, 6);

    private static final Limits ELITES = new Limits(2, 4, 60, 60, 0);

    public static final PerformanceSettings DEFAULTS = new PerformanceSettings(2, 12, 120, 400, 48, 40, 12);

    public PerformanceSettings(int perChunk, int perPlayer, int perFamilyPerWorld, int perWorld, int activeRadius,
            int maxMobsPerTick, int maxModeledNearPlayer) {
        this(perChunk, perPlayer, perFamilyPerWorld, perWorld, activeRadius, maxMobsPerTick, maxModeledNearPlayer,
                3, 8, 64, 1.0, List.of("GriefPrevention", "WorldGuard"), FAUNA, ORIGINALS, ELITES);
    }

    public Limits limits(VariantGroup group) {
        return switch (group) {
            case HOSTILE -> new Limits(perChunk, perPlayer, perFamilyPerWorld, perWorld, maxModeledNearPlayer);
            case FAUNA -> fauna;
            case ORIGINAL -> originals;
            case ELITE -> elites;
        };
    }

    public static PerformanceSettings from(ConfigurationSection section) {

        if (section == null) {
            return DEFAULTS;
        }

        int elitesPerWorld = section.getInt("elites.per-world", ELITES.perWorld());
        int originalsPerPlayer = section.getInt("originals.per-player", ORIGINALS.perPlayer());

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
                section.getDouble("max-explosion-radius", DEFAULTS.maxExplosionRadius()),
                section.isSet("respect-land") ? section.getStringList("respect-land") : DEFAULTS.respectLand(),
                new Limits(
                        section.getInt("fauna.per-chunk", FAUNA.perChunk()),
                        section.getInt("fauna.per-player", FAUNA.perPlayer()),
                        section.getInt("fauna.per-family-per-world", FAUNA.perFamilyPerWorld()),
                        section.getInt("fauna.per-world", FAUNA.perWorld()),
                        section.getInt("fauna.max-modeled-near-player", FAUNA.maxModeledNearPlayer())),
                new Limits(
                        section.getInt("originals.per-chunk", ORIGINALS.perChunk()),
                        originalsPerPlayer,
                        section.getInt("originals.per-family-per-world", ORIGINALS.perFamilyPerWorld()),
                        section.getInt("originals.per-world", ORIGINALS.perWorld()),
                        originalsPerPlayer),
                new Limits(
                        section.getInt("elites.per-chunk", ELITES.perChunk()),
                        section.getInt("elites.per-player", ELITES.perPlayer()),
                        elitesPerWorld, elitesPerWorld, ELITES.maxModeledNearPlayer()));
    }

}
