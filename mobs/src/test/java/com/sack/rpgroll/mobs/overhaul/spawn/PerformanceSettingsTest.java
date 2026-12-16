package com.sack.rpgroll.mobs.overhaul.spawn;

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
}
