package com.sack.rpgroll.utilities;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TransportLimitsTest {
    @Test void anOldConfigGetsTheNewLimitsAndKeepsTheRest() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("# Idioma\nlanguage: en\nlimits:\n  per-player: 7\n  # cables\n  cables-per-chunk: 9\n");
        assertTrue(UtilitiesPlugin.addTransportLimits(y));
        assertFalse(UtilitiesPlugin.addTransportLimits(y));
        String saved = y.saveToString();
        assertTrue(saved.contains("# Idioma") && saved.contains("  # cables") && saved.contains("  # Extractores"), saved);
        y.loadFromString(saved);
        assertEquals(7, y.getInt("limits.per-player"));
        assertEquals(9, y.getInt("limits.cables-per-chunk"));
        assertEquals(300, y.getInt("limits.transport-per-player"));
        assertEquals(64, y.getInt("limits.transport-per-chunk"));
        assertTrue(y.getBoolean("effects.pipes"));
    }

    @Test void oneThatWasChangedStaysAsItIs() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("limits:\n  transport-per-chunk: -1\neffects:\n  pipes: false\n");
        assertFalse(UtilitiesPlugin.addTransportLimits(y));
        assertEquals(-1, y.getInt("limits.transport-per-chunk"));
        assertFalse(y.getBoolean("effects.pipes"));
    }
}
