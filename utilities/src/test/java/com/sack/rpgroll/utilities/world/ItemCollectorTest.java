package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.machine.MachineType;
import com.sack.rpgroll.utilities.world.ZoneWorld.Loose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ItemCollectorTest extends ZoneFixture {
    private ItemCollector collector;

    @BeforeEach void place() {
        var def = TestBlocks.def("c", "{type: collector, collects: items, tier: 1, radius: 4, energy: 20, rate: 16}");
        collector = new ItemCollector(def, world, () -> items, stacks);
        place(def, collector);
    }

    @Test void whoseItIsAndWhoMayTakeIt() {
        UUID me = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        assertTrue(ItemCollector.free(loose(0, 0, null, null, true, false), me));
        assertFalse(ItemCollector.free(loose(1, 500, null, null, true, false), me)); // aún no se puede coger
        assertFalse(ItemCollector.free(loose(0, 500, other, null, true, false), me));
        assertTrue(ItemCollector.free(loose(0, 500, me, null, true, false), me));
        assertFalse(ItemCollector.free(loose(0, 500, null, null, false, false), me)); // los mobs no pueden
        assertFalse(ItemCollector.free(loose(0, 500, null, null, true, true), me)); // de otro plugin
        assertFalse(ItemCollector.free(loose(0, 199, null, other, true, false), me));
        assertTrue(ItemCollector.free(loose(0, 200, null, other, true, false), me));
        assertTrue(ItemCollector.free(loose(0, 0, null, me, true, false), me));
    }

    private Loose loose(int delay, int age, UUID owner, UUID thrower, boolean mobs, boolean foreign) {
        return new Loose(UUID.randomUUID(), new BlockPos("w", 0, 64, 0), null, delay, age, owner, thrower, mobs, foreign);
    }

    @Test void wholeStacksIntoTheOutput() {
        Loose stone = world.drop(stacks.of("STONE", 40), 1);
        world.drop(stacks.of("DIRT", 5), 2);
        pass();
        assertEquals("STONE x40", out(0));
        assertEquals("DIRT x5", out(1));
        assertTrue(world.items.isEmpty());
        assertEquals(DeviceState.PROCESSING, d.state);
        assertEquals(10_000 - 40, EnergySpec.stored(d));
        assertTrue(d.toRow().absorbed().containsAll(List.of(stone.id(), world.swallowed))); // y los que se tragó
        assertEquals(1, pushed.size());
        pass();
        assertEquals(DeviceState.NO_INPUT, d.state);
    }

    @Test void whatDoesNotFitWholeStaysAndDoesNotBlock() {
        fillOutput();
        d.inventory.extract(MachineType.OUTPUT, 64, false);
        d.inventory.insertAll(List.of(stacks.of("STONE", 60)), MachineType.OUTPUT, MachineType.OUTPUT + 1, false);
        world.drop(stacks.of("STONE", 5), 1);
        world.drop(stacks.of("STONE", 4), 2);
        pass();
        assertEquals("STONE x64", out(0));
        assertEquals(1, world.items.size());
        int looks = world.looks;
        pass();
        assertEquals(DeviceState.OUTPUT_FULL, d.state);
        assertEquals(looks, world.looks); // lleno del todo: ni mira el suelo
    }

    @Test void rateAndEnergyAreTheLimit() {
        for (int i = 0; i < 20; i++) world.drop(stacks.of("STONE", 1), i);
        pass();
        assertEquals("STONE x16", out(0));
        EnergySpec.setStored(d, 50);
        pass();
        assertEquals("STONE x18", out(0));
        pass();
        assertEquals(DeviceState.NO_ENERGY, d.state);
        assertEquals(2, world.items.size());
    }

    @Test void theFilterAdmitsOrRejects() {
        world.drop(stacks.of("STONE", 1), 1);
        world.drop(stacks.of("DIRT", 1), 1);
        assertTrue(collector.mark(d, 3, stacks.of("STONE", 9)));
        pass();
        assertEquals("STONE", out(0));
        assertEquals("", out(1));
        assertFalse(ItemCollector.except(d));
        ItemCollector.toggle(d);
        assertTrue(ItemCollector.except(d));
        world.drop(stacks.of("STONE", 1), 1);
        pass();
        assertEquals("STONE", out(0));
        assertEquals("DIRT", out(1));
        assertTrue(collector.mark(d, 3, stacks.air()));
        pass(); // sin marcas entra todo
        assertEquals("STONE x2", out(0));
    }

    @Test void deniedPlacesAreRememberedAndNeverBlockTheRest() {
        for (int x = 1; x <= 17; x++) {
            world.drop(stacks.of("STONE", 1), x);
            world.locked.add(new BlockPos("w", x, 64, 0));
        }
        world.drop(stacks.of("DIRT", 1), 18);
        pass();
        assertEquals(16, world.asked);
        assertEquals(DeviceState.LOCKED, d.state);
        assertEquals("", out(0));
        pass();
        assertEquals("DIRT", out(0));
        assertEquals(18, world.asked);
        pass();
        assertEquals(DeviceState.LOCKED, d.state);
        assertEquals(18, world.asked);
        world.locked.clear();
        for (int i = 0; i < 12; i++) pass();
        assertTrue(world.items.isEmpty());
    }

    @Test void stopsWithoutItsOwnerOrItsSignal() {
        world.drop(stacks.of("STONE", 1), 1);
        world.online = false;
        pass();
        assertEquals(DeviceState.LOCKED, d.state);
        world.online = true;
        Redstone.cycle(d);
        pass();
        assertEquals(DeviceState.OFF, d.state);
        assertEquals(0, world.looks);
        world.powered = true;
        pass();
        assertEquals("STONE", out(0));
    }

    @Test void speedCollectsMore() {
        d.inventory.insertAll(List.of(stacks.of("PAPER#upgrade_speed", 1)), MachineType.UPGRADE, MachineType.UPGRADE + 1, false);
        for (int i = 0; i < 30; i++) world.drop(stacks.of("STONE", 1), i);
        pass();
        assertEquals("STONE x22", out(0));
        assertEquals(10_000 - 22 * 28, EnergySpec.stored(d)); // un 40 % más por cada uno
        assertFalse(zone.accepts(d, 0, stacks.of("STONE", 1)));
        assertTrue(zone.accepts(d, MachineType.UPGRADE, stacks.of("PAPER#upgrade_speed", 1)));
        assertFalse(zone.accepts(d, MachineType.UPGRADE, stacks.of("PAPER#upgrade_parallel", 1)));
    }
}
