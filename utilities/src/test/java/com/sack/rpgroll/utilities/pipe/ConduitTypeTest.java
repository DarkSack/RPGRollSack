package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.EnergyRole;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.api.LimitGroup;
import com.sack.rpgroll.utilities.block.TestBlocks;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.junit.jupiter.api.Assertions.*;

class ConduitTypeTest {
    @Test void carriesWhatItsFileSays() {
        assertEquals(Set.of(Carry.FLUID), FLUIDS.carries());
        assertEquals(Set.of(Carry.values()), UNIVERSAL.carries());
        assertNull(FLUIDS.energy());
        assertEquals(new EnergySpec(0, 2_000, 2_000, EnergyRole.CABLE, 0), UNIVERSAL.energy()); // la de un cable de su nivel
        assertEquals(LimitGroup.CABLE, UNIVERSAL.limitGroup());
        assertEquals(Material.BARRIER, UNIVERSAL.carrier());
        assertEquals(0, UNIVERSAL.inventorySize());
    }

    @Test void aFileWithoutAGoodListIsSkipped() {
        for (String bad : List.of("", ", carries: []", ", carries: [steam]", ", carries: [fluid, fluid]", ", carries: fluid", ", carries: [1]")) {
            assertEquals("c: carries", assertThrows(IllegalArgumentException.class,
                    () -> TestBlocks.def("c", "{type: conduit, tier: 2" + bad + "}"), bad).getMessage(), bad);
        }
    }
}
