package com.sack.rpgroll.combat.mastery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.Map;

class MasterySettingsTest {

    @Test
    void theBundledFileLoads() {
        MasterySettings s = MasterySettings.from(YamlConfiguration.loadConfiguration(
                new File("src/main/resources/mastery.yml")));
        assertTrue(s.enabled());
        assertEquals(30, s.curve().maxLevel());
        assertEquals(29, s.points(30));
        assertEquals(10, s.tree().nodes().size());
        // Moderado: lo más que se saca de daño con el árbol más el nivel 30 no pasa de un cuarto.
        double tree = s.tree().bonus(Map.of("edge", 3, "ferocity", 2, "berserk", 1), Bonus.DAMAGE);
        assertTrue(tree + 29 * s.damagePerLevel() <= 0.25, String.valueOf(tree));
        assertEquals(0.25, s.experience().spawner());
        assertEquals(24 * 3_600_000L, s.resetCooldownMs());
    }

    @Test
    void anEmptyFileHasDefaults() {
        assertFalse(MasterySettings.DISABLED.enabled());
        assertEquals(100, MasterySettings.from(new YamlConfiguration()).curve().base());
    }

    @Test
    void rejectsAnUnknownBonus() throws Exception {
        YamlConfiguration c = new YamlConfiguration();
        c.loadFromString("tree: { a: { bonus: { luck: 1 } } }");
        assertThrows(IllegalArgumentException.class, () -> MasterySettings.from(c));
    }
}
