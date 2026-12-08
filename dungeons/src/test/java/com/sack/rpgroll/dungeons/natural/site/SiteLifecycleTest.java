package com.sack.rpgroll.dungeons.natural.site;

import com.sack.rpgroll.dungeons.natural.NaturalDefinition;
import com.sack.rpgroll.dungeons.natural.Naturals;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SiteLifecycleTest {

    private static SiteRecord cleared(long at) {
        SiteRecord record = new SiteRecord("forgotten_crypt");
        record.markCleared(at);
        return record;
    }

    @Test
    void wakesWhenNeverVisited() {
        assertTrue(SiteLifecycle.canWake(null, Naturals.crypt(), true, 0));
        assertTrue(SiteLifecycle.canWake(new SiteRecord("forgotten_crypt"), Naturals.crypt(), true, 0));
    }

    @Test
    void noWakeWhenNotLive() {
        assertFalse(SiteLifecycle.canWake(null, Naturals.crypt(), false, 0));
    }

    @Test
    void noWakeWhenClearedAndNeverRespawns() {
        assertFalse(SiteLifecycle.canWake(cleared(0), Naturals.crypt(), true, Long.MAX_VALUE));
    }

    @Test
    void wakesAfterRespawnElapsed() {
        NaturalDefinition n = Naturals.withRespawn(Naturals.crypt(), 1000);
        assertTrue(SiteLifecycle.canWake(cleared(0), n, true, 1000));
    }

    @Test
    void noWakeBeforeRespawnElapsed() {
        NaturalDefinition n = Naturals.withRespawn(Naturals.crypt(), 1000);
        assertFalse(SiteLifecycle.canWake(cleared(0), n, true, 999));
    }

    @Test
    void sleepsAfterSixtySecondsAlone() {
        assertTrue(SiteLifecycle.shouldSleep(0, 60_000));
        assertFalse(SiteLifecycle.shouldSleep(0, 59_999));
    }
}
