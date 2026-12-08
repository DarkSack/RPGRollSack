package com.sack.rpgroll.combat.mastery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class MasteryCurveTest {

    private final MasteryCurve curve = new MasteryCurve(30, 100, 1.12);

    @Test
    void eachLevelCostsMoreThanTheLast() {
        assertEquals(100, curve.toNext(1), 1e-9);
        assertEquals(112, curve.toNext(2), 1e-9);
        assertEquals(0, curve.toNext(30), "el máximo no sube más");
    }

    @Test
    void levelFromTotalExperience() {
        assertEquals(1, curve.level(0));
        assertEquals(1, curve.level(99.9));
        assertEquals(2, curve.level(100));
        assertEquals(3, curve.level(212));
        assertEquals(30, curve.level(1e12), "tope en el máximo");
    }

    @Test
    void totalIsWhatTheLevelNeeds() {
        assertEquals(0, curve.total(1));
        assertEquals(212, curve.total(3), 1e-9);
        assertEquals(curve.level(curve.total(17)), 17);
    }

    @Test
    void rejectsNonsense() {
        assertThrows(IllegalArgumentException.class, () -> new MasteryCurve(0, 100, 1.1));
        assertThrows(IllegalArgumentException.class, () -> new MasteryCurve(10, 0, 1.1));
        assertThrows(IllegalArgumentException.class, () -> new MasteryCurve(10, 100, 0.9));
    }
}
