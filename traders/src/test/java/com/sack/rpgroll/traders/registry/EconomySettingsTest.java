package com.sack.rpgroll.traders.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

class EconomySettingsTest {

    static EconomySettings parse(String yaml) throws Exception {
        return EconomySettings.parse(TraderParserTest.yaml(yaml));
    }

    @Test
    void theBundledFileAndTheDefaultsAreTheSame() throws Exception {
        EconomySettings s = parse(Files.readString(Path.of("src/main/resources/economy.yml")));
        assertEquals(1_000_000, s.maxPrice());
        assertEquals(0.40, s.maxDiscount());
        assertEquals(0.10, s.minSpread());
        assertEquals(0.25, s.stockFactor());
        assertEquals(new EconomySettings.Demand(true, 0.01, 0.50, Duration.ofHours(6), 0.10), s.demand());
        assertTrue(s.auditOnStart());
        assertFalse(s.disableCycles());
        assertEquals(s, parse(""));
    }

    @Test
    void multipliers() throws Exception {
        EconomySettings s = parse("rarities: {Rare: 1.5}\nlevels: {1: 1.0, 5: 0.9}\narbitrage: {on-cycle: disable}\n");
        assertEquals(1.5, s.rarity("rare"));
        assertEquals(1.0, s.rarity("inventada"));
        assertEquals(1.0, s.level(4));
        assertEquals(0.9, s.level(7));
        assertEquals(1.0, parse("levels: {3: 2.0}\n").level(1));
        assertTrue(s.disableCycles());
    }

    @ParameterizedTest
    @ValueSource(strings = {"min-spread: 2", "max-discount: 1", "stock-factor: -0.1", "max-price: 0",
            "demand: {max: 1}", "demand: {per-trade: .nan}", "demand: {half-life: 0h}", "rarities: {rare: 0}",
            "levels: {uno: 1}", "levels: {1: -1}", "arbitrage: {on-cycle: explotar}"})
    void rejects(String yaml) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> parse(yaml + "\n"));
        assertTrue(e.getMessage().startsWith("economy.yml: " + yaml.substring(0, yaml.indexOf(':'))), e.getMessage());
    }
}
