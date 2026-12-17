package com.sack.rpgroll.mobs.listener;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerSnapshotTest {

    private final UUID near = UUID.randomUUID();
    private final UUID far = UUID.randomUUID();

    private PlayerSnapshot snapshot() {
        return PlayerSnapshot.of(List.of(near, far),
                List.of(new double[]{3, 64, 0}, new double[]{20, 64, 0}), "world");
    }

    @Test
    void nearestInRange() {
        assertEquals(Optional.of(near), snapshot().nearest(0, 64, 0, 30));
    }

    @Test
    void outOfRangeEmpty() {
        assertTrue(snapshot().nearest(0, 64, 0, 2).isEmpty());
    }

    @Test
    void withinReturnsAll() {
        assertEquals(2, snapshot().within(0, 64, 0, 25).size());
        assertEquals(List.of(near), snapshot().within(0, 64, 0, 5));
    }
}
