package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TableTypeTest {
    @Test void tableOneNeedsNoEnergyAndOthersConsume() {
        List<TableType> all = List.of(TestBlocks.table(1), TestBlocks.table(2), TestBlocks.table(3));
        assertEquals(List.of("station_tech_basic", "station_industrial", "station_advanced"),
                all.stream().map(DeviceType::id).toList());
        assertEquals(List.of(1, 2, 3), all.stream().map(DeviceType::tier).toList());
        assertNull(all.get(0).energy());
        assertEquals(new EnergySpec(100_000, 500, 0, EnergyRole.CONSUMER, 0), all.get(1).energy());
        assertEquals(new EnergySpec(1_000_000, 2_000, 0, EnergyRole.CONSUMER, 0), all.get(2).energy());
        for (TableType t : all) {
            assertEquals(t.id(), TableType.id(t.tier()));
            assertEquals("rpgroll_utilities:" + t.id(), t.itemModel());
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
                new TableType(TestBlocks.def("station_industrial", "{type: table, tier: 2}"), EnergyConfig.load(y),
                        () -> BlockLook.of("station_industrial")).energy());
    }

    @Test void tableMenuFollowsTheFile() {
        assertEquals("table", TestBlocks.table(2).menu());
        BlockLook mine = new BlockLook("rpgroll_utilities:station_industrial", "rpgroll_utilities:station_industrial_on", "my_bg");
        assertEquals("my_bg", new TableType(TestBlocks.def("station_industrial", "{type: table, tier: 2, menu: my_bg}"),
                EnergyConfig.DEFAULTS, () -> mine).menu());
    }

    @Test void idOfEachTier() {
        assertEquals("station_tech_basic", TableType.id(1));
        assertEquals("station_industrial", TableType.id(2));
        assertEquals("station_advanced", TableType.id(3));
        assertEquals("station_quantum", TableType.id(4));
    }

    /** No hay mesa T5: lo de nivel 5 lo hace la fabricadora molecular. */
    @Test void thereIsNoTableOutsideTheFourTiers() {
        assertThrows(IllegalArgumentException.class, () -> TableType.id(0));
        assertThrows(IllegalArgumentException.class, () -> TableType.id(5));
    }
}
