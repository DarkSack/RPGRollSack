package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.machine.ItemMachineFixture;
import com.sack.rpgroll.utilities.machine.MachineType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MinerWorkTest extends ItemMachineFixture {
    private static final BlockPos AT = new BlockPos("w", 0, 64, -1);
    private final FakeFront world = new FakeFront();
    private final Set<BlockPos> devices = new HashSet<>();

    @BeforeEach void place() {
        var def = TestBlocks.def("m", "{type: miner, tier: 2, ticks: 40, energy: 800, deny: [SPONGE]}");
        place(def, new MinerWork(def, world, devices::contains));
        world.blocks.put(AT, "STONE");
        world.drops = List.of(stacks.of("COBBLESTONE", 1));
    }

    private void pass(int ticks) {
        world.now += ticks;
        type.tick(d, ticks);
    }

    @Test void breaksAndKeepsTheDrops() {
        pass(39);
        assertEquals(0, world.events);
        pass(1);
        assertEquals("COBBLESTONE", out(0));
        assertFalse(world.blocks.containsKey(AT));
        pass(10);
        assertEquals(DeviceState.NO_INPUT, d.state);
        assertEquals(1, world.events);
        assertEquals(0, type.inputSlots());
    }

    @Test void aFullOutputBreaksNothing() {
        fillOutput();
        pass(40);
        pass(10);
        assertEquals(DeviceState.OUTPUT_FULL, d.state);
        assertEquals(0, world.events);
        assertEquals("STONE", world.material(AT));
    }

    @Test void whatItLeavesAlone() {
        world.blocks.put(AT, "SPONGE");
        pass(40);
        assertEquals(DeviceState.NO_INPUT, d.state);
        world.blocks.put(AT, "CHEST");
        world.special.add("CHEST");
        pass(40);
        assertEquals(DeviceState.NO_INPUT, d.state);
        world.blocks.put(AT, "WAXED_COPPER_GRATE");
        devices.add(AT); // el listener de dispositivos lo rompería a nombre del dueño
        pass(40);
        assertEquals(DeviceState.NO_INPUT, d.state);
        assertEquals(0, world.events);
        assertEquals(0, world.asked);
    }

    @Test void aCancelledBreakWaits() {
        world.cancelled = true;
        pass(40);
        assertEquals(1, world.events);
        assertEquals("STONE", world.material(AT));
        assertEquals("", out(0));
        for (int i = 0; i < 19; i++) pass(10);
        assertEquals(DeviceState.LOCKED, d.state);
        assertEquals(1, world.events);
        world.cancelled = false;
        pass(10);
        pass(40);
        assertEquals("COBBLESTONE", out(0));
    }

    @Test void whatAnotherPluginDropsGoesInToo() {
        world.extra = List.of(stacks.of("RUBY", 2));
        pass(40);
        assertEquals("COBBLESTONE", out(0));
        assertEquals("RUBY x2", out(1));
        world.blocks.put(AT, "STONE");
        world.natural = false; // la mena de otro plugin suelta solo lo suyo
        world.extra = List.of(stacks.of("RUBY", 1));
        pass(40);
        assertEquals("COBBLESTONE", out(0));
        assertEquals("RUBY x3", out(1));
    }

    @Test void theExtraThatDoesNotFitFallsThere() {
        fillOutput();
        d.inventory.extract(MachineType.OUTPUT, 64, false);
        world.extra = List.of(stacks.of("RUBY", 2));
        pass(40);
        assertEquals("COBBLESTONE", out(0));
        assertEquals(1, world.spilled.size());
        assertEquals("RUBY", stacks.kind(world.spilled.getFirst()));
    }

    @Test void anotherBlockStartsAgain() {
        pass(30);
        world.blocks.put(AT, "DIRT");
        pass(30);
        assertEquals(0, world.events);
        pass(10);
        assertEquals(1, world.events);
    }
}
