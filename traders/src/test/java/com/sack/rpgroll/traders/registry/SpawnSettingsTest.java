package com.sack.rpgroll.traders.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

class SpawnSettingsTest {

    @Test
    void bundledFile() throws Exception {
        SpawnSettings s = SpawnSettings.parse(
                TraderParserTest.yaml(Files.readString(Path.of("src/main/resources/spawn.yml"))));
        assertTrue(s.enabled());
        assertEquals(Duration.ofSeconds(60), s.checkEvery());
        assertEquals(0.10, s.chance());
        assertEquals(16, s.minDistance());
        assertEquals(48, s.maxDistance());
        assertEquals(12, s.attempts());
        assertEquals(Duration.ofMinutes(20), s.defaultLifetime());
        assertEquals(Duration.ofMinutes(20), s.playerCooldown());
        assertEquals(20, s.maxGlobal());
        assertEquals(8, s.maxPerWorld());
        assertEquals(128, s.limitRadius());
        assertEquals(1, s.maxInRadius());
        assertEquals(Map.of("common", 100.0, "uncommon", 40.0, "rare", 12.0, "epic", 3.0, "legendary", 1.0),
                s.rarities());
        assertEquals(48, s.announceRadius());
        assertEquals(48, s.campRadius());
        assertEquals(2.0, s.campBoost());
        assertTrue(!s.appear().sound().isEmpty() && !s.leave().particle().isEmpty());
        // El archivo de fábrica y los valores por defecto del código dicen lo mismo, salvo los efectos.
        SpawnSettings d = SpawnSettings.parse(TraderParserTest.yaml(""));
        assertEquals(d.rarities(), s.rarities());
        assertEquals(d.maxGlobal(), s.maxGlobal());
    }

    @Test
    void clampsNonsense() throws Exception {
        SpawnSettings s = SpawnSettings.parse(TraderParserTest.yaml(
                "chance: 5\ndistance: {min: 60, max: 20}\nrarities: {common: -3, raro: 2}\n"));
        assertEquals(1.0, s.chance());
        assertEquals(20, s.minDistance());
        assertEquals(60, s.maxDistance());
        assertEquals(Map.of("common", 0.0, "raro", 2.0), s.rarities());
        assertEquals(1.0, SpawnSettings.parse(TraderParserTest.yaml("camp: {chance-multiplier: 0}")).campBoost());
        assertEquals(10.0, SpawnSettings.parse(TraderParserTest.yaml("camp: {chance-multiplier: 50}")).campBoost());
        assertEquals(1.0, SpawnSettings.parse(TraderParserTest.yaml("camp: {chance-multiplier: .nan}")).campBoost());
        assertEquals(128, SpawnSettings.parse(TraderParserTest.yaml("camp: {radius: 5000}")).campRadius());
        assertThrows(IllegalArgumentException.class,
                () -> SpawnSettings.parse(TraderParserTest.yaml("check-every: 0s\n")));
    }
}
