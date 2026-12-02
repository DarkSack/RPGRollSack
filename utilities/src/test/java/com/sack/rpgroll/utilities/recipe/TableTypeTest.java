package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TableTypeTest {
    @Test void tableOneNeedsNoEnergyAndOthersConsume() {
        List<DeviceType> all = TableType.all(EnergyConfig.DEFAULTS);
        assertEquals(List.of("station_tech_basic", "station_industrial", "station_advanced"),
                all.stream().map(DeviceType::id).toList());
        assertEquals(List.of(1, 2, 3), all.stream().map(DeviceType::tier).toList());
        assertNull(all.get(0).energy());
        assertEquals(new EnergySpec(100_000, 500, 0, EnergyRole.CONSUMER, 0), all.get(1).energy());
        assertEquals(new EnergySpec(1_000_000, 2_000, 0, EnergyRole.CONSUMER, 0), all.get(2).energy());
        for (DeviceType t : all) {
            assertEquals(t.id(), TableType.id(t.tier()));
            assertEquals(0, t.inventorySize());
            assertEquals(0, t.tickInterval());
            assertFalse(t.plainDrop(), t.id());
        }
    }

    @Test void energyComesFromTheTierInEnergyYml() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("tiers.2.capacity", 777);
        y.set("tiers.2.transfer", 33);
        assertEquals(new EnergySpec(777, 33, 0, EnergyRole.CONSUMER, 0),
                new TableType(2, EnergyConfig.load(y)).energy());
    }

    @Test void thereIsNoTableOutsideTheThreeTiers() {
        assertThrows(IllegalArgumentException.class, () -> TableType.id(0));
        assertThrows(IllegalArgumentException.class, () -> new TableType(4, EnergyConfig.DEFAULTS));
    }
}
