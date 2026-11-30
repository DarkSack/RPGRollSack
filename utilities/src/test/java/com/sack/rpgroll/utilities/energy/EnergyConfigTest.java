package com.sack.rpgroll.utilities.energy;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EnergyConfigTest {

    private static YamlConfiguration bundled() {
        return YamlConfiguration.loadConfiguration(
                new InputStreamReader(EnergyConfigTest.class.getResourceAsStream("/energy.yml"), StandardCharsets.UTF_8));
    }

    @Test void bundledFileMatchesTheBalanceTable() {
        EnergyConfig c = EnergyConfig.load(bundled());
        assertEquals(List.of(), c.problems());
        assertEquals(10, c.intervalTicks());
        assertEquals(0, c.lossPercent());
        assertEquals(new EnergyConfig.Tier(10_000, 100), c.tier(1));
        assertEquals(new EnergyConfig.Tier(100_000, 500), c.tier(2));
        assertEquals(new EnergyConfig.Tier(1_000_000, 2_000), c.tier(3));
        assertEquals(EnergyConfig.DEFAULTS.tier(3), c.tier(3));
        assertFalse(bundled().getStringList("biomass.items").isEmpty());
    }

    @Test void invalidValuesAreReportedAndKeepTheDefault() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("""
                network:
                  interval-ticks: 0
                  loss-percent: 150
                tiers:
                  '2':
                    capacity: -5
                    transfer: abc
                """);
        EnergyConfig c = EnergyConfig.load(y);
        assertEquals(10, c.intervalTicks());
        assertEquals(0, c.lossPercent());
        assertEquals(new EnergyConfig.Tier(100_000, 500), c.tier(2));
        assertEquals(List.of("network.interval-ticks", "network.loss-percent", "tiers.2.capacity", "tiers.2.transfer"),
                c.problems());
    }

    @Test void validValuesAreRead() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("""
                network:
                  interval-ticks: 4
                  loss-percent: 5
                tiers:
                  '1': {capacity: 20, transfer: 2}
                """);
        EnergyConfig c = EnergyConfig.load(y);
        assertEquals(List.of(), c.problems());
        assertEquals(4, c.intervalTicks());
        assertEquals(5, c.lossPercent());
        assertEquals(new EnergyConfig.Tier(20, 2), c.tier(1));
        assertEquals(new EnergyConfig.Tier(100_000, 500), c.tier(2)); // lo que falta queda por defecto
        assertThrows(IllegalArgumentException.class, () -> c.tier(4));
    }

    @Test void aSectionThatIsNotASectionIsReported() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("network: 5\ntiers: [1, 2]\n");
        EnergyConfig c = EnergyConfig.load(y);
        assertEquals(List.of("network", "tiers"), c.problems());
        assertEquals(10, c.intervalTicks());
        assertEquals(new EnergyConfig.Tier(10_000, 100), c.tier(1));
    }
}
