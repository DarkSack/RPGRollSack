package com.sack.rpgroll.combat.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ChargeTest {

    private final Charge charge = new Charge();

    @Test
    void countsTheTicksSinceItStarted() {
        charge.start("maza", 100, 20);
        assertEquals(30, charge.ticks("maza", 130));
    }

    @Test
    void chargingWithOneWeaponDoesNotChargeAnother() {
        charge.start("daga", 100, 20);
        assertEquals(0, charge.ticks("maza", 130));
    }

    @Test
    void completesExactlyOnce() {
        charge.start("maza", 100, 20);
        assertFalse(charge.completes(119));
        assertTrue(charge.completes(120));
        assertFalse(charge.completes(121));
        charge.stop();
        assertFalse(charge.completes(120));
    }

    /** Morir o atacar agachado no deja una carga «de toda la vida». */
    @Test
    void stoppedOrNeverStartedIsZero() {
        assertEquals(0, charge.ticks("maza", 130));
        charge.start("maza", 100, 20);
        charge.stop();
        assertEquals(0, charge.ticks("maza", 130));
    }
}
