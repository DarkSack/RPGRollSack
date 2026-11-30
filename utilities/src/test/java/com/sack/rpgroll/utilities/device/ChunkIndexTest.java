package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.api.DeviceState;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ChunkIndexTest {
    static Device dev(UUID owner, int x, int z) {
        return dev(owner, x, z, false);
    }

    static Device dev(UUID owner, int x, int z, boolean cable) {
        com.sack.rpgroll.utilities.api.DeviceType t = org.mockito.Mockito.mock(com.sack.rpgroll.utilities.api.DeviceType.class);
        org.mockito.Mockito.when(t.plainDrop()).thenReturn(cable);
        return new Device(UUID.randomUUID(), t, new BlockPos("w", x, 64, z), owner, "PRIVATE",
                DeviceState.OFF, new java.util.HashMap<>(), null);
    }

    @Test void putThenAtAndByIdAndIn() {
        ChunkIndex ix = new ChunkIndex();
        Device d = dev(UUID.randomUUID(), 17, -1);
        ix.put(d);
        assertSame(d, ix.at(new BlockPos("w", 17, 64, -1)).orElseThrow());
        assertSame(d, ix.byId(d.id).orElseThrow());
        assertEquals(new ChunkKey("w", 1, -1), d.pos.chunk());
        assertTrue(ix.in(new ChunkKey("w", 1, -1)).contains(d));
        assertEquals(1, ix.all().size());
    }

    @Test void removeClearsAllThreeViews() {
        ChunkIndex ix = new ChunkIndex();
        Device d = dev(UUID.randomUUID(), 1, 1);
        ix.put(d);
        ix.remove(d.id);
        assertTrue(ix.at(d.pos).isEmpty());
        assertTrue(ix.byId(d.id).isEmpty());
        assertTrue(ix.in(d.pos.chunk()).isEmpty());
    }

    @Test void countsByOwnerAndChunk() {
        ChunkIndex ix = new ChunkIndex();
        UUID a = UUID.randomUUID();
        ix.put(dev(a, 1, 1));
        ix.put(dev(a, 2, 2));
        ix.put(dev(UUID.randomUUID(), 3, 3));
        ix.put(dev(a, 40, 40));
        ix.put(dev(a, 4, 4, true)); // un cable cuenta aparte
        assertEquals(3, ix.countByOwner(a, false));
        assertEquals(3, ix.countIn(new ChunkKey("w", 0, 0), false));
        assertEquals(1, ix.countByOwner(a, true));
        assertEquals(1, ix.countIn(new ChunkKey("w", 0, 0), true));
    }

    @Test void inReturnsACopySafeToIterateWhileRemoving() {
        ChunkIndex ix = new ChunkIndex();
        ix.put(dev(UUID.randomUUID(), 1, 1));
        ix.put(dev(UUID.randomUUID(), 2, 2));
        for (Device d : ix.in(new ChunkKey("w", 0, 0))) {
            ix.remove(d.id);
        }
        assertEquals(0, ix.countIn(new ChunkKey("w", 0, 0), false));
    }
}
