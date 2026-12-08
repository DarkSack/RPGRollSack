package com.sack.rpgroll.combat.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RangedTest {

    private static final Ranged VANILLA = new Ranged(20, 1, 1, 0, 0);
    private static final Ranged LONG = new Ranged(30, 1.15, 1.2, 0, 6);

    @Test
    void followsTheVanillaBowCurve() {
        // El arco vanilla: f = t / 20; (f² + 2f) / 3.
        assertEquals((0.25 + 1) / 3, VANILLA.power(10), 1e-9);
        assertEquals(1, VANILLA.power(20), 1e-9);
        assertEquals(0, VANILLA.power(0), 1e-9);
    }

    @Test
    void aLongBowNeedsItsOwnTicksForAFullDraw() {
        assertTrue(LONG.power(20) < 1);
        assertEquals(1, LONG.power(30), 1e-9);
        assertEquals(1, LONG.power(200), 1e-9);
    }

    @Test
    void aShortBowIsFullSooner() {
        assertEquals(1, new Ranged(12, 0.7, 0.9, 0, 3).power(12), 1e-9);
    }

    @Test
    void rejectsImpossibleValues() {
        assertThrows(IllegalArgumentException.class, () -> new Ranged(0, 1, 1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Ranged(20, 0, 1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Ranged(20, 1, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Ranged(20, 1, 1, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Ranged(20, 1, 1, 0, -1));
    }
}
