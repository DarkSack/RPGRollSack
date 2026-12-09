package com.sack.rpgroll.dungeons.instance;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SuspendedRunsTest {

    private long now = 1_000;
    private final SuspendedRuns runs = new SuspendedRuns(() -> now, 60_000);
    private final UUID ana = UUID.randomUUID();
    private final SessionRecord record = new SessionRecord(UUID.randomUUID(), "crypt", "normal", 0, List.of(ana),
            0, 0, -1, 0, Map.of());

    @Test
    void windowStartsAtAdd() {
        now = 50_000;
        runs.add(record);

        now = 109_999;
        assertEquals(record, runs.claim(ana).orElseThrow());
    }

    @Test
    void claimAfterExpiryIsEmpty() {
        runs.add(record);

        now = 61_000;

        assertTrue(runs.claim(ana).isEmpty());
    }

    @Test
    void someoneElseCannotClaim() {
        runs.add(record);

        assertTrue(runs.claim(UUID.randomUUID()).isEmpty());
        assertEquals(record, runs.claim(ana).orElseThrow());
    }

    @Test
    void expireOnlyOnce() {
        runs.add(record);
        now = 61_000;

        assertEquals(List.of(record), runs.expire());
        assertTrue(runs.claim(ana).isEmpty());
        assertTrue(runs.expire().isEmpty());
    }

    @Test
    void aClaimedRunDoesNotExpire() {
        runs.add(record);
        runs.claim(ana);

        now = 61_000;

        assertTrue(runs.expire().isEmpty());
    }
}
