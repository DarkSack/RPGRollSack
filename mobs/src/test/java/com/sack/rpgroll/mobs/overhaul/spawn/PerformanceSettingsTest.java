package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.mobs.overhaul.variant.VariantGroup;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PerformanceSettingsTest {

    @Test
    void defaultsWhenSectionMissing() {
        assertEquals(new PerformanceSettings(2, 12, 120, 400, 48, 40, 12), PerformanceSettings.from(null));
    }

    @Test
    void readsValues() throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("caps:\n  per-chunk: 3\nactive-radius: 32\n");
        PerformanceSettings s = PerformanceSettings.from(config);
        assertEquals(3, s.perChunk());
        assertEquals(32, s.activeRadius());
        assertEquals(12, s.perPlayer());
    }

    @Test
    void faunaHasItsOwnLimits() throws Exception {
        assertEquals(new PerformanceSettings.Limits(8, 24, 120, 400, 8), PerformanceSettings.from(null).fauna());

        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("caps: {per-chunk: 3}\nfauna: {per-chunk: 5, max-modeled-near-player: 2}");
        PerformanceSettings s = PerformanceSettings.from(config);
        assertEquals(new PerformanceSettings.Limits(5, 24, 120, 400, 2), s.limits(VariantGroup.FAUNA));
        assertEquals(new PerformanceSettings.Limits(3, 12, 120, 400, 12), s.limits(VariantGroup.HOSTILE));
    }

    /** Lo que antes estaba fijo en el código, con el mismo valor. */
    @Test
    void readsTheBehaviourLimits() throws Exception {
        PerformanceSettings before = PerformanceSettings.from(null);
        assertEquals(3, before.periodicEverySeconds());
        assertEquals(8, before.extraSpawnTries());
        assertEquals(64, before.playerLevelRange());
        assertEquals(1.0, before.maxExplosionRadius());

        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("{periodic-every-seconds: 5, extra-spawn-tries: 2, player-level-range: 10, "
                + "max-explosion-radius: 1.5}");
        PerformanceSettings s = PerformanceSettings.from(config);
        assertEquals(5, s.periodicEverySeconds());
        assertEquals(2, s.extraSpawnTries());
        assertEquals(10, s.playerLevelRange());
        assertEquals(1.5, s.maxExplosionRadius());
    }

    /** Una lista vacía es una decisión; que falte la clave (archivo de una versión anterior), no. */
    @Test
    void protectedLandIsRespectedUnlessTheFileSaysOtherwise() throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        assertEquals(java.util.List.of("GriefPrevention", "WorldGuard"), PerformanceSettings.from(config).respectLand());
        config.loadFromString("respect-land: []");
        assertEquals(java.util.List.of(), PerformanceSettings.from(config).respectLand());
    }

    /** Van siempre con modelo: lo que las limita es cuántas nacen, así que las dos cifras son la misma. */
    @Test
    void originalsHaveTheirOwnLimits() throws Exception {
        assertEquals(new PerformanceSettings.Limits(4, 6, 40, 120, 6),
                PerformanceSettings.from(null).limits(VariantGroup.ORIGINAL));

        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("originals: {per-chunk: 1, per-player: 9}");
        assertEquals(new PerformanceSettings.Limits(1, 9, 40, 120, 9),
                PerformanceSettings.from(config).limits(VariantGroup.ORIGINAL));
    }

    @Test
    void elitesHaveTheirOwnLimits() throws Exception {
        assertEquals(new PerformanceSettings.Limits(2, 4, 60, 60, 0),
                PerformanceSettings.from(null).limits(VariantGroup.ELITE));

        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("elites: {per-chunk: 1, per-world: 9}");
        assertEquals(new PerformanceSettings.Limits(1, 4, 9, 9, 0),
                PerformanceSettings.from(config).limits(VariantGroup.ELITE));
    }
}
