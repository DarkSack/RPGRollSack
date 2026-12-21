package com.sack.rpgroll.mobs.overhaul.difficulty;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DifficultySettingsTest {

    private final DifficultySettings bundled = DifficultySettings.from(
            YamlConfiguration.loadConfiguration(new File("src/main/resources/difficulty.yml")));

    static DifficultySettings settings(String yaml) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(yaml);
        } catch (org.bukkit.configuration.InvalidConfigurationException e) {
            throw new IllegalArgumentException(e);
        }
        return DifficultySettings.from(config);
    }

    @Test
    void theBundledFileIsTheDefault() {
        assertEquals(DifficultySettings.from(new YamlConfiguration()), bundled);
        assertTrue(bundled.experience());
    }

    @Test
    void noPlayersIsOne() {
        assertEquals(1, bundled.group(List.of()));
    }

    /** Un veterano no castiga a los novatos que lleva. */
    @Test
    void theMedianIsTheLowerOne() {
        assertEquals(bundled.group(List.of(10)), bundled.group(List.of(60, 10)));
        assertEquals(bundled.group(List.of(30)), bundled.group(List.of(60, 10, 30)));
    }

    @Test
    void goesUpInSteps() {
        assertEquals(1.3, bundled.group(List.of(20)), 1e-9);
        assertEquals(1.3, bundled.group(List.of(24)), 1e-9);
        assertEquals(1.4, bundled.group(List.of(25)), 1e-9);
    }

    @Test
    void belowTheFirstLevelAddsNothing() {
        assertEquals(1, bundled.group(List.of(9)));
        assertEquals(1.1, bundled.group(List.of(10)), 1e-9);
    }

    @Test
    void isCapped() {
        assertEquals(1.6, bundled.group(List.of(500)));
        assertEquals(2.5, bundled.factor("w", "THE_END", 9.0, List.of(500)));
        assertEquals(0.75, bundled.factor("w", "NORMAL", 0.1, List.of()));
    }

    @Test
    void aWorldBeatsItsDimension() {
        DifficultySettings s = settings("worlds: {arena: 1.5}\nregions: {cripta: 1.2}");
        assertEquals(1.5, s.factor("arena", "NETHER", null, List.of()), 1e-9);
        assertEquals(1.1, s.factor("otro", "NETHER", null, List.of()), 1e-9);
        assertEquals(1.0, s.factor("otro", "CUSTOM", null, List.of()), 1e-9);
        assertEquals(1.8, s.factor("arena", "NETHER", 1.2, List.of()), 1e-9);
    }

    @Test
    void damageGrowsHalf() {
        assertEquals(1.3, bundled.damage(1.6), 1e-9);
        assertEquals(0.9, bundled.damage(0.8), 1e-9);
    }

    @Test
    void aZeroStepDoesNotBreakIt() {
        assertEquals(1.1, settings("group: {step: 0}").group(List.of(10)), 1e-9);
    }

}
