package com.sack.rpgroll.mobs.overhaul.spawn;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpawnCapsTest {

    private static PerformanceSettings settings(int perChunk, int perPlayer) {
        return new PerformanceSettings(perChunk, perPlayer, 120, 400, 48, 40, 12);
    }

    @Test
    void capsPerChunk() {
        SpawnCaps caps = new SpawnCaps(settings(2, 12));
        caps.add(UUID.randomUUID(), 5L, "world", "creeper", null);
        assertTrue(caps.allows(5L, "world", "creeper", null));
        caps.add(UUID.randomUUID(), 5L, "world", "creeper", null);
        assertFalse(caps.allows(5L, "world", "creeper", null));
        assertTrue(caps.allows(6L, "world", "creeper", null));
        assertTrue(caps.allows(5L, "world_nether", "creeper", null));
    }

    @Test
    void removeFreesSlot() {
        SpawnCaps caps = new SpawnCaps(settings(1, 12));
        UUID id = UUID.randomUUID();
        caps.add(id, 5L, "world", "creeper", null);
        assertFalse(caps.allows(5L, "world", "creeper", null));
        caps.remove(id);
        assertTrue(caps.allows(5L, "world", "creeper", null));
        assertEquals(0, caps.count("world", "creeper"));
    }

    @Test
    void perPlayerCountsNearest() {
        SpawnCaps caps = new SpawnCaps(settings(10, 1));
        UUID player = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        caps.add(UUID.randomUUID(), 1L, "world", "creeper", player);
        assertFalse(caps.allows(2L, "world", "creeper", player));
        assertTrue(caps.allows(2L, "world", "creeper", other));
    }

    @Test
    void moveChunkUpdatesCounts() {
        SpawnCaps caps = new SpawnCaps(settings(1, 12));
        UUID id = UUID.randomUUID();
        caps.add(id, 5L, "world", "creeper", null);
        caps.moveChunk(id, 6L);
        assertTrue(caps.allows(5L, "world", "creeper", null));
        assertFalse(caps.allows(6L, "world", "creeper", null));
    }
}
