package com.sack.rpgroll.magic.engine;

import com.sack.rpgroll.fx.core.EffectParser;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreatureVisualsTest {

    private static boolean tied(String effect) throws Exception {
        return CreatureVisuals.tied(new EffectParser().parse(YamlConfiguration.loadConfiguration(
                new File("../fx/src/main/resources/effects/" + effect + ".yml"))));
    }

    @Test
    void visualTiedToTheCasterIsSkipped() throws Exception {
        assertTrue(tied("frost_wave"));
        assertTrue(tied("arcane_storm"));
        assertFalse(tied("frost_shatter"));
        assertFalse(tied("meteor_strike"));
    }

}
