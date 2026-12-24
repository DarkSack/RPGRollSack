package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.world.ZoneWorld.Counted;
import org.bukkit.Material;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DetectorTypeTest {
    private final FakeZone world = new FakeZone();
    private final DetectorType type = new DetectorType(
            TestBlocks.def("detector", "{type: detector, tier: 2, radius: 8, energy: 20}"), EnergyConfig.DEFAULTS, world,
            () -> BlockLook.of("detector"));
    private final Device d = new Device(UUID.randomUUID(), type, new BlockPos("w", 0, 64, 0), UUID.randomUUID(), "PRIVATE",
            DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, new FakeStacks()));

    @BeforeEach void charge() {
        EnergySpec.setStored(d, 1_000);
        DetectorType.number(d, 3);
    }

    private int pass(int players) {
        world.counts.put(Counted.PLAYERS, players);
        type.tick(d, 20);
        return world.power;
    }

    @Test void atLeastOrFewerThan() {
        assertEquals(0, pass(2));
        assertEquals(DeviceState.OFF, d.state);
        assertEquals(15, pass(3));
        assertEquals(DeviceState.PROCESSING, d.state);
        assertEquals(1_000 - 40, EnergySpec.stored(d));
        assertEquals(3, type.seen(d));
        DetectorType.flip(d);
        assertTrue(DetectorType.fewer(d));
        assertEquals(0, pass(3));
        assertEquals(15, pass(2));
    }

    @Test void whatItCounts() {
        world.counts.put(Counted.ITEMS, 9);
        assertEquals(Counted.PLAYERS, DetectorType.counted(d));
        DetectorType.counted(d, -1);
        assertEquals(Counted.ITEMS, DetectorType.counted(d));
        assertEquals(15, pass(0));
        DetectorType.counted(d, 1);
        assertEquals(Counted.PLAYERS, DetectorType.counted(d));
        assertEquals(0, pass(0));
    }

    @Test void theNumberStaysInItsLimits() {
        DetectorType.number(d, -8);
        assertEquals(1, DetectorType.number(d));
        DetectorType.number(d, 900);
        assertEquals(64, DetectorType.number(d));
        d.data("detector_number", "abc");
        assertEquals(1, DetectorType.number(d));
    }

    @Test void onlyWritesWhenItChangesAndPutsItRight() {
        pass(3);
        pass(4);
        assertEquals(1, world.writes);
        world.power = 7; // alguien la tocó
        assertEquals(15, pass(3));
        assertEquals(2, world.writes);
    }

    @Test void silentWithoutOwnerOrEnergy() {
        pass(3);
        world.online = false;
        assertEquals(0, pass(3));
        assertEquals(DeviceState.LOCKED, d.state);
        assertEquals(-1, type.seen(d));
        world.online = true;
        assertEquals(15, pass(3));
        EnergySpec.setStored(d, 19);
        assertEquals(0, pass(3));
        assertEquals(DeviceState.NO_ENERGY, d.state);
        assertEquals(19, EnergySpec.stored(d));
    }

    @Test void silencedByHand() {
        pass(3);
        type.silence(d);
        assertEquals(0, world.power);
        type.silence(d);
        assertEquals(2, world.writes);
    }

    @Test void itsBlockCanGiveASignal() {
        assertEquals(Material.TARGET, type.carrier());
        assertEquals(20, type.tickInterval());
        assertEquals(0, type.inventorySize());
    }
}
