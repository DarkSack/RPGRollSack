package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.block.BlockDef;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceInventory;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.machine.ItemMachineFixture;

import java.util.HashMap;
import java.util.UUID;

/** Una máquina de zona montada sin servidor. */
abstract class ZoneFixture extends ItemMachineFixture {
    final FakeZone world = new FakeZone();
    ZoneType zone;

    void place(BlockDef def, ZoneWork work) {
        zone = new ZoneType(def, EnergyConfig.DEFAULTS, work, world, () -> items, pushed::add, () -> BlockLook.of(def.id()));
        d = new Device(UUID.randomUUID(), zone, new BlockPos("w", 0, 64, 0), UUID.randomUUID(), "PRIVATE", DeviceState.OFF,
                new HashMap<>(), new DeviceInventory(zone.inventorySize(), stacks));
        EnergySpec.setStored(d, 10_000);
    }

    void pass() {
        world.now += 20;
        zone.tick(d, 20);
    }
}
