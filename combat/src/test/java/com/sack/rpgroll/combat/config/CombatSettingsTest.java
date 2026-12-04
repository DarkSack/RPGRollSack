package com.sack.rpgroll.combat.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

class CombatSettingsTest {

    private static YamlConfiguration bundled(String name) {
        return YamlConfiguration.loadConfiguration(new InputStreamReader(
                CombatSettingsTest.class.getResourceAsStream("/" + name), StandardCharsets.UTF_8));
    }

    @Test
    void bundledFilesMatchTheDefaults() {
        YamlConfiguration none = new YamlConfiguration();
        assertEquals(CombatSettings.from(none, none, none, none),
                CombatSettings.from(bundled("config.yml"), bundled("combat.yml"), bundled("stamina.yml"),
                        bundled("pvp.yml")));
    }

    @Test
    void readsTheFourFiles() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("disabled-worlds", java.util.List.of("Lobby"));
        YamlConfiguration combat = new YamlConfiguration();
        combat.set("secondary-targets", "all");
        combat.set("damage.pve", 1.3);
        combat.set("timing.buffer-ticks", 7);
        YamlConfiguration stamina = new YamlConfiguration();
        stamina.set("source", "none");
        stamina.set("exhausted-damage", 0.3);
        YamlConfiguration pvp = new YamlConfiguration();
        pvp.set("damage", 0.5);
        pvp.set("friendly-fire", true);

        CombatSettings s = CombatSettings.from(config, combat, stamina, pvp);

        assertFalse(s.enabledIn("lobby"));
        assertTrue(s.enabledIn("world"));
        assertFalse(s.hostileOnly());
        assertEquals(1.3, s.rules().pve());
        assertEquals(0.5, s.rules().pvp());
        assertEquals(0.3, s.rules().exhausted());
        assertEquals(7, s.timing().buffer());
        assertEquals(CombatSettings.StaminaSource.NONE, s.stamina().source());
        assertTrue(s.pvp().friendlyFire());
    }

    @Test
    void unknownStaminaSourceFallsBackToAuto() {
        YamlConfiguration none = new YamlConfiguration();
        YamlConfiguration stamina = new YamlConfiguration();
        stamina.set("source", "magia");
        assertEquals(CombatSettings.StaminaSource.AUTO, CombatSettings.from(none, none, stamina, none).stamina().source());
    }
}
