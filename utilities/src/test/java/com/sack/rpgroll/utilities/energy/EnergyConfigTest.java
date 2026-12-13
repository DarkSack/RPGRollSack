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
        assertEquals(new EnergyConfig.Tier(10_000, 100, 250), c.tier(1));
        assertEquals(new EnergyConfig.Tier(100_000, 500, 1_000), c.tier(2));
        assertEquals(new EnergyConfig.Tier(1_000_000, 2_000, 4_000), c.tier(3));
        assertEquals(EnergyConfig.DEFAULTS.tier(3), c.tier(3));
        assertEquals(new EnergyConfig.Tier(10_000_000, 10_000, 16_000), c.tier(4));
        assertEquals(new EnergyConfig.Tier(100_000_000, 50_000, 64_000), c.tier(5));
        assertEquals(EnergyConfig.DEFAULTS.tier(5), c.tier(5));
        assertEquals(List.of(), c.legacy());
        for (String old : List.of("coal", "solar", "lava", "combustion", "biomass")) {
            assertFalse(bundled().contains(old), old + " ya está en blocks/");
        }
    }

    /** Un energy.yml de antes con las secciones de los generadores: se avisa de cada una, sin dar problemas. */
    @Test void oldGeneratorSectionsAreReported() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("""
                coal:
                  re-per-tick: 99
                tiers:
                  '1':
                    capacity: 5000
                biomass:
                  items: [WHEAT]
                """);
        EnergyConfig c = EnergyConfig.load(y);
        assertEquals(List.of("coal", "biomass"), c.legacy());
        assertEquals(List.of(), c.problems());
        assertEquals(5_000, c.tier(1).capacity());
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
        assertEquals(new EnergyConfig.Tier(100_000, 500, 1_000), c.tier(2));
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
        assertEquals(new EnergyConfig.Tier(20, 2, 250), c.tier(1));
        assertEquals(new EnergyConfig.Tier(100_000, 500, 1_000), c.tier(2)); // lo que falta queda por defecto
        assertThrows(IllegalArgumentException.class, () -> c.tier(6));
    }

    @Test void aSectionThatIsNotASectionIsReported() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("network: 5\ntiers: [1, 2]\n");
        EnergyConfig c = EnergyConfig.load(y);
        assertEquals(List.of("network", "tiers"), c.problems());
        assertEquals(10, c.intervalTicks());
        assertEquals(new EnergyConfig.Tier(10_000, 100, 250), c.tier(1));
    }

    @Test void fluidTransferDefaults() {
        EnergyConfig c = EnergyConfig.load(bundled());
        for (int tier = 1; tier <= 3; tier++) {
            long expected = new long[] {250, 1_000, 4_000}[tier - 1];
            assertEquals(expected, c.tier(tier).fluidTransfer());
            assertEquals(expected, EnergyConfig.DEFAULTS.tier(tier).fluidTransfer());
            assertTrue(bundled().contains("tiers." + tier + ".fluid-transfer"));
        }
    }

    @Test void badFluidTransferFallsBack() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("tiers:\n  '1': {fluid-transfer: 0}\n  '2': {fluid-transfer: 500}\n");
        EnergyConfig c = EnergyConfig.load(y);
        assertEquals(250, c.tier(1).fluidTransfer());
        assertEquals(500, c.tier(2).fluidTransfer());
        assertEquals(List.of("tiers.1.fluid-transfer"), c.problems());
    }

    /** Un energy.yml de antes de la 4C, sin los niveles 4 y 5: los de por defecto, sin avisar de nada. */
    @Test void oldFileWithoutTiers4And5UsesTheDefaults() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("""
                tiers:
                  '1': {capacity: 10000, transfer: 100, fluid-transfer: 250}
                  '2': {capacity: 100000, transfer: 500, fluid-transfer: 1000}
                  '3': {capacity: 1000000, transfer: 2000, fluid-transfer: 4000}
                """);
        EnergyConfig c = EnergyConfig.load(y);
        assertEquals(List.of(), c.problems());
        assertEquals(EnergyConfig.DEFAULTS.tier(4), c.tier(4));
        assertEquals(EnergyConfig.DEFAULTS.tier(5), c.tier(5));
    }

    @Test void tiersZeroAndSixAreRejected() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> EnergyConfig.DEFAULTS.tier(0));
        assertThrows(IllegalArgumentException.class, () -> EnergyConfig.DEFAULTS.tier(6));
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("tiers:\n  '4': 7\n  '5': {capacity: 0}\n");
        EnergyConfig c = EnergyConfig.load(y);
        assertEquals(List.of("tiers.4", "tiers.5.capacity"), c.problems());
        assertEquals(EnergyConfig.DEFAULTS.tier(5), c.tier(5));
    }
}
