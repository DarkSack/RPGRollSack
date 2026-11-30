package com.sack.rpgroll.utilities.energy.storage;

import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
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

    @Test void threeBatteriesFollowTheTierTable() {
        List<BatteryType> all = BatteryType.all(CFG);
        assertEquals(List.of("energy_cell", "battery_bank", "accumulator_industrial"),
                all.stream().map(BatteryType::id).toList());
        long[][] expected = {{10_000, 100}, {100_000, 500}, {1_000_000, 2_000}};
        for (int i = 0; i < 3; i++) {
            BatteryType b = all.get(i);
            assertEquals(i + 1, b.tier());
            assertEquals(new EnergySpec(expected[i][0], expected[i][1], expected[i][1], EnergyRole.STORAGE, 0), b.energy());
            assertEquals(0, b.inventorySize());
            assertEquals(org.bukkit.Material.WAXED_COPPER_GRATE, b.carrier()); // deja pasar la luz: F3
        }
    }
}
