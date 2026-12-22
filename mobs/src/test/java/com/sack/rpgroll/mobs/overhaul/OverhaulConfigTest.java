package com.sack.rpgroll.mobs.overhaul;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OverhaulConfigTest {

    @Test
    void updateDisablesReplacement() {
        assertFalse(OverhaulConfig.firstInstall(true, null));
    }

    @Test
    void freshInstallEnables() {
        assertTrue(OverhaulConfig.firstInstall(false, null));
    }

    /** Sin esto, al actualizar aparecerían osos y cocodrilos en un servidor en marcha. */
    @Test
    void updatingAServerKeepsThemOff() {
        assertTrue(OverhaulConfig.SWITCHES.contains("overhaul.originals"));
        assertTrue(org.bukkit.configuration.file.YamlConfiguration
                .loadConfiguration(new java.io.File("src/main/resources/config.yml")).getBoolean("overhaul.originals"));
    }

    @Test
    void explicitValueKept() {
        assertTrue(OverhaulConfig.firstInstall(true, true));
        assertFalse(OverhaulConfig.firstInstall(false, false));
    }

    @Test
    void updatingAServerKeepsElitesOff() {
        assertTrue(OverhaulConfig.SWITCHES.contains("overhaul.elites"));
        assertTrue(org.bukkit.configuration.file.YamlConfiguration
                .loadConfiguration(new java.io.File("src/main/resources/config.yml")).getBoolean("overhaul.elites"));
    }

    @Test
    void bossesStartOffWhenUpdating() {
        assertTrue(OverhaulConfig.SWITCHES.contains("overhaul.bosses"));
        assertTrue(ContentPack.FOLDERS.contains("encounters"));
        assertTrue(org.bukkit.configuration.file.YamlConfiguration
                .loadConfiguration(new java.io.File("src/main/resources/config.yml")).getBoolean("overhaul.bosses"));
    }
}
