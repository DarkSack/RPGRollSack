package com.sack.rpgroll.combat.stamina;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StaminaPoolTest {

    private final StaminaPool pool = new StaminaPool(100, 10, 20);

    @Test
    void startsFullAndNeverGoesBelowZero() {
        assertEquals(100, pool.value(0), 1e-9);
        pool.spend(130, 0);
        assertEquals(0, pool.value(0), 1e-9);
    }

    @Test
    void recoversAfterTheDelayUpToTheMaximum() {
        pool.spend(50, 100);
        assertEquals(50, pool.value(120), 1e-9);
        assertEquals(60, pool.value(140), 1e-9);
        assertEquals(100, pool.value(1000), 1e-9);
    }

    @Test
    void spendingAgainKeepsWhatWasRecoveredAndRestartsTheDelay() {
        pool.spend(50, 0);
        pool.spend(10, 40);
        assertEquals(50, pool.value(60), 1e-9);
        assertEquals(60, pool.value(80), 1e-9);
    }
}
