package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.machine.Filter;
import com.sack.rpgroll.utilities.pipe.Crossings.Why;
import com.sack.rpgroll.utilities.world.FakeWorld;
import com.sack.rpgroll.utilities.world.Redstone;
import org.junit.jupiter.api.Test;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.junit.jupiter.api.Assertions.*;

class CrossingsTest {
    final FakeWorld world = new FakeWorld();
    final Crossings crossings = crossings(world, () -> world.now);
    final Device bridge = device(BRIDGE, 0, 0, 0);

    @Test void eachButtonCutsOnlyItsOwn() {
        for (Carry off : Carry.values()) {
            Crossing.toggle(bridge, off);
            for (Carry c : Carry.values()) assertEquals(c != off, crossings.lets(bridge, c));
            assertEquals(Why.WORKING, crossings.why(bridge));
            Crossing.toggle(bridge, off);
        }
        for (Carry c : Carry.values()) Crossing.toggle(bridge, c);
        assertEquals(Why.OFF, crossings.why(bridge));
    }

    @Test void theMarksOnlyCountForItems() {
        Filter.mark(bridge, 0, STACKS.of("iron", 1), ITEMS, STACKS);
        assertTrue(crossings.lets(bridge, STACKS.of("iron", 5)));
        assertFalse(crossings.lets(bridge, STACKS.of("gold", 5)));
        assertTrue(crossings.lets(bridge, Carry.FLUID));
        Filter.toggle(bridge);
        assertFalse(crossings.lets(bridge, STACKS.of("iron", 5)));
        assertTrue(crossings.lets(bridge, STACKS.of("gold", 5)));
        Crossing.toggle(bridge, Carry.ITEM);
        assertFalse(crossings.lets(bridge, STACKS.of("gold", 5)));
    }

    @Test void theSignalCutsEverything() {
        Redstone.cycle(bridge);                            // solo con señal
        assertFalse(crossings.lets(bridge, Carry.ENERGY));
        assertEquals(Why.NO_SIGNAL, crossings.why(bridge));
        world.powered = true;
        assertTrue(crossings.lets(bridge, Carry.ENERGY));
        Redstone.cycle(bridge);                            // solo sin señal
        assertFalse(crossings.lets(bridge, STACKS.of("iron", 1)));
    }

    @Test void theLastMinuteIsCountedByKind() {
        Device to = device(RECEIVER, 9, 0, 0);
        crossings.passed(bridge, null, Carry.ITEM, 5);
        crossings.passed(bridge, to, Carry.ITEM, 3);
        crossings.passed(bridge, to, Carry.ENERGY, 60_000_000L);
        assertEquals(8, crossings.lastMinute(bridge, Carry.ITEM));
        assertEquals(3, crossings.lastMinute(to, Carry.ITEM));
        assertEquals(60_000_000L, crossings.lastMinute(bridge, Carry.ENERGY));
        assertEquals(0, crossings.lastMinute(bridge, Carry.FLUID));
        world.now += 1_400;
        assertEquals(0, crossings.lastMinute(bridge, Carry.ITEM));
    }
}
