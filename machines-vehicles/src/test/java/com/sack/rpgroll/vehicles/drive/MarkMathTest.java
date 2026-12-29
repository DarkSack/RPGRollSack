package com.sack.rpgroll.vehicles.drive;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MarkMathTest {
    @Test void aStraightLineCrossesEachBlockOnce() {
        assertArrayEquals(new double[] {2, 3}, MarkMath.over(.5, 0, 0, 10, 0, 2), 1e-6); // yaw 0 = +z
        assertArrayEquals(new double[] {9, 9.5}, MarkMath.over(.5, 0, 0, 9.5, 0, 9), 1e-6);
        assertNull(MarkMath.over(.5, 0, 0, 10, 1, 2));
        assertNull(MarkMath.over(.5, 0, 0, 10, 0, 10));
        assertArrayEquals(new double[] {1, 2}, MarkMath.over(5, .5, 90, 4, 3, 0), 1e-6); // yaw 90 = -x
    }

    @Test void aDiagonalLineMissesTheCorners() {
        double[] t = MarkMath.over(0, 0, -45, 10, 1, 1);
        assertArrayEquals(new double[] {Math.sqrt(2), 2 * Math.sqrt(2)}, t, 1e-6);
        assertNull(MarkMath.over(0, 0, -45, 10, 1, 0));
    }

    @Test void breakingTheMiddleLeavesTwo() {
        assertEquals(2, MarkMath.without(16, 5, 6).size());
        assertEquals(1, MarkMath.without(16, 0, 1).size());
        assertEquals(0, MarkMath.without(1, 0, 1).size());
        assertEquals(1, MarkMath.without(5.1, 4, 5).size());
    }

    @Test void paintingOverItIsNoticedButTheEndsJoin() {
        assertTrue(MarkMath.along(.5, 0, 0, 16, .5, 8, 0));
        assertTrue(MarkMath.along(.5, 0, 0, 16, .6, 8, 180));
        assertFalse(MarkMath.along(.5, 0, 0, 16, .5, 16, 0));
        assertFalse(MarkMath.along(.5, 0, 0, 16, .5, 8, 90)); // un cruce
        assertFalse(MarkMath.along(.5, 0, 0, 16, 1.5, 8, 0)); // la de al lado
    }
}
