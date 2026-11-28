package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DeviceRowTest {
    @Test void deviceRoundTripsThroughARow() {
        FakeStacks fake = new FakeStacks();
        DeviceType type = mock(DeviceType.class);
        when(type.id()).thenReturn("furnace");
        when(type.inventorySize()).thenReturn(9);
        DeviceInventory inv = new DeviceInventory(9, fake);
        inv.insert(fake.of("A", 64), false);
        inv.insert(fake.of("A", 5), false);
        Map<String, String> data = new HashMap<>(Map.of("fuel", "10", "mode", "fast"));
        Device d = new Device(UUID.randomUUID(), type, new BlockPos("w", 1, 2, 3), UUID.randomUUID(), "PUBLIC",
                DeviceState.ON, data, inv);

        DeviceRow row = d.toRow();
        assertEquals("furnace", row.type());
        Device back = Device.fromRow(row, type, fake);

        assertEquals(d.id, back.id);
        assertEquals(d.pos, back.pos);
        assertEquals(DeviceState.ON, back.state);
        assertEquals(data, back.data);
        assertEquals(64, back.inventory.get(0).getAmount());
        assertEquals(5, back.inventory.get(1).getAmount());
    }
}
