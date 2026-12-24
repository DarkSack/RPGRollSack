package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.machine.ItemMachineFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PlacerWorkTest extends ItemMachineFixture {
    private static final BlockPos AT = new BlockPos("w", 0, 64, -1);
    private final FakeFront world = new FakeFront();

    @BeforeEach void place() {
        var def = TestBlocks.def("p", "{type: placer, tier: 2, ticks: 20, energy: 200, deny: [TNT]}");
        place(def, new PlacerWork(def, world, () -> items));
    }

    private void pass(int ticks) {
        world.now += ticks;
        type.tick(d, ticks);
    }

    @Test void placesTheFirstThatFits() {
        assertEquals(3, put("SAND", 3));
        assertEquals(2, put("STONE", 2));
        world.special.add("SAND"); // aquí no se sostiene
        pass(20);
        assertEquals("STONE", world.material(AT));
        assertEquals("SAND x3", at(0));
        assertEquals("STONE", at(1));
        pass(10);
        assertEquals(DeviceState.OUTPUT_FULL, d.state); // el hueco ya está ocupado
        world.blocks.clear();
        pass(20);
        world.blocks.clear();
        pass(10);
        assertEquals(DeviceState.OUTPUT_FULL, d.state); // solo queda la arena
    }

    @Test void whatItAccepts() {
        for (String no : new String[] {"STONE#renombrada", "PAPER#casing_basic", "CHEST", "PLAYER_HEAD", "OAK_DOOR", "TNT", "IRON_INGOT"}) {
            assertEquals(0, put(no, 1), no);
        }
        assertEquals(1, put("DIRT", 1));
    }

    @Test void nothingInside() {
        pass(20);
        assertEquals(DeviceState.NO_INPUT, d.state);
        assertEquals(0, world.asked);
    }

    @Test void aCancelledPlacementSpendsNothing() {
        put("STONE", 2);
        world.cancelled = true;
        pass(20);
        for (int i = 0; i < 10; i++) pass(10);
        assertEquals(1, world.events);
        assertEquals("STONE x2", at(0));
        assertEquals(DeviceState.LOCKED, d.state);
        assertFalse(world.blocks.containsKey(AT));
    }
}
