package com.sack.rpgroll.utilities.energy.storage;

import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BatteryTypeTest {
    static final EnergyConfig CFG = EnergyConfig.load(YamlConfiguration.loadConfiguration(new InputStreamReader(
            BatteryTypeTest.class.getResourceAsStream("/energy.yml"), StandardCharsets.UTF_8)));

    static BatteryType battery(String id, int tier, String extra) {
        return new BatteryType(TestBlocks.def(id, "{type: battery, tier: " + tier + extra + "}"), CFG, () -> BlockLook.of(id));
    }

    @Test void threeBatteriesFollowTheTierTable() {
        List<BatteryType> all = List.of(battery("energy_cell", 1, ""), battery("battery_bank", 2, ""),
                battery("accumulator_industrial", 3, ""));
        long[][] expected = {{10_000, 100}, {100_000, 500}, {1_000_000, 2_000}};
        for (int i = 0; i < 3; i++) {
            BatteryType b = all.get(i);
            assertEquals(i + 1, b.tier());
            assertEquals("rpgroll_utilities:" + b.id(), b.itemModel());
            assertEquals(new EnergySpec(expected[i][0], expected[i][1], expected[i][1], EnergyRole.STORAGE, 0), b.energy());
            assertEquals(0, b.inventorySize());
            assertEquals(org.bukkit.Material.WAXED_COPPER_GRATE, b.carrier()); // deja pasar la luz: F3
        }
    }

    @Test void batteryCopyHasItsCapacity() {
        BatteryType b = battery("battery_big", 1, ", capacity: 50000");
        assertEquals("battery_big", b.id());
        assertEquals(new EnergySpec(50_000, 100, 100, EnergyRole.STORAGE, 0), b.energy()); // transfer, la del nivel 1
        assertEquals(new EnergySpec(10_000, 7, 7, EnergyRole.STORAGE, 0), battery("battery_slow", 1, ", transfer: 7").energy());
    }
}
