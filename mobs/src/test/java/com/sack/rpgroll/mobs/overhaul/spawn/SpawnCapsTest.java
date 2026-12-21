package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.mobs.overhaul.variant.VariantGroup;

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

    /** Los animales no desaparecen solos: si contaran juntos, una granja dejaría el chunk sin hostiles. */
    @Test
    void aFullHerdLeavesRoomForHostiles() {
        SpawnCaps caps = new SpawnCaps(PerformanceSettings.DEFAULTS);
        UUID player = UUID.randomUUID();
        for (int i = 0; i < 8; i++) {
            assertTrue(caps.allows(VariantGroup.FAUNA, 5L, "world", "cow", player));
            caps.add(UUID.randomUUID(), VariantGroup.FAUNA, 5L, "world", "cow", player);
        }
        assertFalse(caps.allows(VariantGroup.FAUNA, 5L, "world", "cow", player));
        assertTrue(caps.allows(VariantGroup.HOSTILE, 5L, "world", "creeper", player));
        assertEquals(8, caps.count("world", "cow"));
    }

    @Test
    void removeFreesTheRightGroup() {
        SpawnCaps caps = new SpawnCaps(settings(1, 12));
        UUID cow = UUID.randomUUID();
        UUID creeper = UUID.randomUUID();
        caps.add(cow, VariantGroup.FAUNA, 5L, "world", "cow", null);
        caps.add(creeper, VariantGroup.HOSTILE, 5L, "world", "creeper", null);
        caps.remove(cow);
        assertFalse(caps.allows(VariantGroup.HOSTILE, 5L, "world", "creeper", null));
        caps.remove(creeper);
        assertTrue(caps.allows(VariantGroup.HOSTILE, 5L, "world", "creeper", null));
    }

    @Test
    void moveChunkKeepsTheGroup() {
        SpawnCaps caps = new SpawnCaps(settings(1, 12));
        UUID cow = UUID.randomUUID();
        caps.add(cow, VariantGroup.FAUNA, 5L, "world", "cow", null);
        caps.moveChunk(cow, 6L);
        assertTrue(caps.allows(VariantGroup.HOSTILE, 6L, "world", "creeper", null));
        for (int i = 0; i < 7; i++) {
            caps.add(UUID.randomUUID(), VariantGroup.FAUNA, 6L, "world", "cow", null);
        }
        assertFalse(caps.allows(VariantGroup.FAUNA, 6L, "world", "cow", null));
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

    @Test
    void aFullHerdOfOriginalsLeavesRoomForTheRest() {
        SpawnCaps caps = new SpawnCaps(PerformanceSettings.DEFAULTS);
        UUID player = UUID.randomUUID();
        for (int i = 0; i < 4; i++) {
            assertTrue(caps.allows(VariantGroup.ORIGINAL, 5L, "world", "deer", player));
            caps.add(UUID.randomUUID(), VariantGroup.ORIGINAL, 5L, "world", "deer", player);
        }
        assertFalse(caps.allows(VariantGroup.ORIGINAL, 5L, "world", "deer", player));
        assertTrue(caps.allows(VariantGroup.FAUNA, 5L, "world", "cow", player));
        assertTrue(caps.allows(VariantGroup.HOSTILE, 5L, "world", "creeper", player));
    }
}
