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
}
