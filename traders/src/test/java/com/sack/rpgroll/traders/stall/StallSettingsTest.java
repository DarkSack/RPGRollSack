package com.sack.rpgroll.traders.stall;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.model.ItemRef;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.time.Duration;

class StallSettingsTest {

    static StallSettings parse(String yaml) throws Exception {
        YamlConfiguration c = new YamlConfiguration();
        c.loadFromString(yaml);
        return StallSettings.parse(c.getConfigurationSection("stalls"));
    }

    /** Quien viene de la 0.7.0 no tiene la sección, y vale lo mismo que el archivo de fábrica. */
    @Test
    void anOlderFileHasTheFactoryValues() {
        StallSettings factory = StallSettings.parse(YamlConfiguration.loadConfiguration(
                new File("src/main/resources/config.yml")).getConfigurationSection("stalls"));
        assertEquals(new StallSettings("player_stand", ItemRef.parse("traders:licencia"), 2, 3456, Duration.ofSeconds(5)), factory);
        assertEquals(factory, StallSettings.parse(null));
    }

    @Test
    void everythingCanBeChanged() throws Exception {
        assertEquals(new StallSettings("otro", ItemRef.parse("minecraft:paper"), 5, 64, Duration.ofMinutes(1)),
                parse("stalls: { trader: OTRO, license: paper, max-per-player: 5, max-stock: 64, chest-every: 1m }"));
        assertNull(parse("stalls: { license: \"\" }").license(), "vacía = no hace falta");
    }

    @Test
    void aBadTimeSaysWhere() {
        String said = assertThrows(IllegalArgumentException.class, () -> parse("stalls: { chest-every: rato }")).getMessage();
        assertTrue(said.startsWith("config.yml: stalls.chest-every"), said);
    }

    @Test
    void aBadLicenseSaysWhere() {
        String said = assertThrows(IllegalArgumentException.class, () -> parse("stalls: { license: \"traders:\" }")).getMessage();
        assertTrue(said.startsWith("config.yml: stalls.license"), said);
    }
}
