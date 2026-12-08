package com.sack.rpgroll.combat.mastery;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import java.util.UUID;

class XpLimiterTest {

    private static final UUID A = UUID.randomUUID();
    private static final UUID B = UUID.randomUUID();

    @Test
    void oneTargetGivesNoMoreThanItsCap() {
        XpLimiter limiter = new XpLimiter(1000);
        assertEquals(20, limiter.grant(A, 20, 30, 0), 1e-9);
        assertEquals(10, limiter.grant(A, 20, 30, 1000), 1e-9, "solo queda hasta el tope de 30");
        assertEquals(0, limiter.grant(A, 20, 30, 2000), 1e-9);
        assertEquals(20, limiter.grant(B, 20, 30, 2000), 1e-9, "otro objetivo empieza de cero");
    }

    @Test
    void theMinuteCapIsShared() {
        XpLimiter limiter = new XpLimiter(50);
        assertEquals(30, limiter.grant(A, 30, 100, 0), 1e-9);
        assertEquals(20, limiter.grant(B, 30, 100, 10_000), 1e-9);
        assertEquals(0, limiter.grant(B, 30, 100, 20_000), 1e-9);
        assertEquals(30, limiter.grant(B, 30, 100, 61_000), 1e-9, "el primero ya salió del minuto");
    }

    @Test
    void forgetsTargetsAfterAWhile() {
        XpLimiter limiter = new XpLimiter(1000);
        limiter.grant(A, 30, 30, 0);
        assertEquals(30, limiter.grant(A, 30, 30, XpLimiter.TARGET_MEMORY_MS + 1), 1e-9);
    }
}
