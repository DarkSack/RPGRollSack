package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.fluid.Experience;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrbCollectorTest extends ZoneFixture {
    @BeforeEach void place() {
        var def = TestBlocks.def("x", "{type: collector, collects: experience, tier: 2, radius: 6, energy: 20, capacity: 1000}");
        place(def, new OrbCollector(def, world));
    }

    @Test void orbsBecomeLiquid() {
        var orb = world.orb(21, 1); // uno de 7 puntos con cuenta 3
        pass();
        assertEquals(420, d.fluids.amount(2));
        assertEquals(Experience.FLUID, d.fluids.fluid(2));
        assertTrue(world.orbs.isEmpty());
        assertTrue(d.toRow().absorbed().contains(orb.id()));
        assertEquals(DeviceState.PROCESSING, d.state);
        assertTrue(zone.experience());
        assertFalse(zone.wet());
        assertEquals(1, pushed.size());
    }

    @Test void onlyWholeOrbsThatFit() {
        world.orb(40, 1); // 800 de 1000 mB
        world.orb(11, 1); // 220: no cabe entero
        world.orb(10, 1);
        pass();
        assertEquals(1000, d.fluids.amount(2));
        assertEquals(1, world.orbs.size());
        pass();
        assertEquals(DeviceState.OUTPUT_FULL, d.state);
        world.orbs.clear();
        world.orbs.add(new ZoneWorld.Orb(java.util.UUID.randomUUID(), d.pos, 1, true)); // de otro plugin
        d.fluids.drain(2, 500, false);
        pass();
        assertEquals(DeviceState.NO_INPUT, d.state);
    }

    @Test void onlyExperienceGoesIn() {
        assertEquals(100, d.fluids.fill(Experience.FLUID, 100, true));
        assertEquals(0, d.fluids.fill("water", 100, true));
    }
}
