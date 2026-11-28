package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DeviceDisplaysTest {
    private static ItemDisplay display(World w, UUID id, double x) {
        ItemDisplay e = mock(ItemDisplay.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(pdc.get(any(), any(PersistentDataType.class))).thenReturn(id.toString());
        when(e.getPersistentDataContainer()).thenReturn(pdc);
        when(e.getLocation()).thenReturn(new Location(w, x + 0.5, 64.5, 3.5));
        return e;
    }

    @Test void removeOnlyTouchesTheDisplayAtThatPosition() {
        World w = mock(World.class);
        Chunk chunk = mock(Chunk.class);
        when(w.getChunkAt(0, 0)).thenReturn(chunk);
        UUID id = UUID.randomUUID();
        ItemDisplay atP = display(w, id, 5), atQ = display(w, id, 6);
        when(chunk.getEntities()).thenReturn(new Entity[]{atP, atQ});
        Device p = new Device(id, mock(DeviceType.class), new BlockPos("w", 5, 64, 3), UUID.randomUUID(), "TRUSTED",
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, null));

        new DeviceDisplays(n -> w).remove(p);

        verify(atP).remove();
        verify(atQ, never()).remove();
    }
}
