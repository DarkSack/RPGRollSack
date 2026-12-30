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
        assertEquals(500, y.getInt("limits.storage-per-player"));
        assertEquals(128, y.getInt("limits.storage-per-chunk"));
        assertTrue(y.getBoolean("effects.pipes"));
        assertEquals(512, y.getInt("links.wireless-range"));
        assertEquals("auto", y.getString("links.dimensional-worlds"));
        assertTrue(saved.contains("  # Mundos entre los que"), saved);
        assertEquals(512, y.getInt("indexer.max-chests"));
        assertTrue(y.getBoolean("indexer.download-names"));
        YamlConfiguration jar = YamlConfiguration.loadConfiguration(new java.io.File("src/main/resources/config.yml"));
        assertEquals(jar.getConfigurationSection("orders").getValues(true), y.getConfigurationSection("orders").getValues(true));
        assertTrue(saved.contains("# Los pedidos de RPGRoll") && saved.contains("  # Unidades de un pedido"), saved);
        assertTrue(saved.contains("  # Cuántos cofres ve") && saved.contains("  # Baja de Mojang"), saved);
    }

    private static final java.util.Map<String, String> NAMES = java.util.Map.of("overworld", "casa", "the_nether", "casa_nether", "the_end", "casa_the_end");
    private final java.util.List<String> warned = new java.util.ArrayList<>();

    private com.sack.rpgroll.utilities.pipe.Links.Rules links(String yaml) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(yaml);
        return UtilitiesPlugin.linkRules(y, NAMES::get, warned::add);
    }

    @Test void theLinksReadTheirOptions() throws Exception {
        var auto = links("links:\n  wireless-range: 100\n  dimensional-worlds: auto\n");
        assertEquals(100, auto.range());
        assertEquals(java.util.Set.of("casa", "casa_nether", "casa_the_end"), auto.worlds());
        assertEquals(auto, links("links:\n  wireless-range: 100\n"));
        var list = links("links:\n  wireless-range: -1\n  dimensional-worlds: [casa, minas]\n");
        assertEquals(-1, list.range());
        assertEquals(java.util.Set.of("casa", "minas"), list.worlds());
        assertEquals(java.util.Set.of(), links("links:\n  dimensional-worlds: []\n").worlds());
        assertEquals(java.util.List.of(), warned);
        assertEquals(512, links("links:\n  wireless-range: mucho\n").range());
        assertEquals(512, links("links:\n  wireless-range: -2\n").range());
        assertEquals(auto.worlds(), links("links:\n  dimensional-worlds: casa\n").worlds());
        assertEquals(3, warned.size());
    }

    @Test void oneThatWasChangedStaysAsItIs() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("limits:\n  transport-per-chunk: -1\n  storage-per-chunk: 9\neffects:\n  pipes: false\nlinks:\n  wireless-range: 9\n  dimensional-worlds: [a]\n"
                + "indexer:\n  max-chests: 40\n  download-names: false\norders:\n  enabled: false\n");
        assertFalse(UtilitiesPlugin.addTransportLimits(y));
        assertEquals(-1, y.getInt("limits.transport-per-chunk"));
        assertFalse(y.getBoolean("effects.pipes"));
        assertEquals(9, y.getInt("links.wireless-range"));
        assertEquals(40, y.getInt("indexer.max-chests"));
        assertFalse(y.getBoolean("indexer.download-names"));
    }
}
