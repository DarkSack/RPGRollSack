package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.machine.ItemMachineFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FisherWorkTest extends ItemMachineFixture {
    private final FakeFront world = new FakeFront();
    private final Deque<Double> rolls = new ArrayDeque<>();

    @BeforeEach void place() {
        var def = TestBlocks.def("f", "{type: fisher, tier: 2, ticks: 400, energy: 6000, loot: {junk: 10, treasure: 5,"
                + " fish: {COD: 60, SALMON: 40}, junk-items: {STICK: 1}, treasure-items: {SADDLE: 1}}}");
        place(def, new FisherWork(def, world, () -> items, rolls::poll));
        for (int x = 0; x < 11; x++) world.water.add(new BlockPos("w", x % 4, 64, -1 - x / 4));
        rolls.addAll(List.of(0.5, 0.0, 0.05, 0.0, 0.5, 0.7, 0.12, 0.0));
    }

    private void pass(int ticks) {
        world.now += ticks;
        type.tick(d, ticks);
    }

    private void twelve() {
        world.water.add(new BlockPos("w", 3, 64, -3));
    }

    @Test void needsEnoughWater() {
        pass(400);
        assertEquals(DeviceState.NO_INPUT, d.state);
        twelve();
        pass(200);
        pass(200);
        assertEquals("COD", out(0));
    }

    @Test void theLootFollowsItsTable() {
        twelve();
        for (int i = 0; i < 4; i++) pass(400);
        assertEquals(List.of("COD", "STICK", "SALMON", "SADDLE"), List.of(out(0), out(1), out(2), out(3)));
    }

    @Test void waterIsCountedNowAndThen() {
        twelve();
        pass(10);
        world.water.clear();
        pass(190);
        assertEquals(DeviceState.PROCESSING, d.state);
        pass(10);
        assertEquals(DeviceState.NO_INPUT, d.state);
    }

    @Test void aFullOutputDoesNotFish() {
        twelve();
        fillOutput();
        pass(400);
        assertEquals(DeviceState.OUTPUT_FULL, d.state);
        assertEquals(8, rolls.size());
    }

    @Test void neverReadsAnUnloadedChunk() {
        world.unloaded.add(new BlockPos("w", 3, 64, -1)); // y FakeFront protesta si se lee
        pass(400);
        assertEquals(DeviceState.NO_INPUT, d.state);
    }
}
