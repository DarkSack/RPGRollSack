package com.sack.rpgroll.utilities.math;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SafeMathTest {

    @Test void addSaturates() { assertEquals(Long.MAX_VALUE, SafeMath.add(Long.MAX_VALUE - 1, 5)); }

    @Test void subSaturatesLow() { assertEquals(Long.MIN_VALUE, SafeMath.sub(Long.MIN_VALUE + 1, 5)); }

    @Test void mulSaturatesBothSigns() {
        assertEquals(Long.MAX_VALUE, SafeMath.mul(Long.MAX_VALUE / 2, 3));
        assertEquals(Long.MIN_VALUE, SafeMath.mul(Long.MAX_VALUE / 2, -3));
    }

    @Test void mulNegativeTimesNegativeSaturatesHigh() {
        assertEquals(Long.MAX_VALUE, SafeMath.mul(Long.MIN_VALUE, -1));
    }

    @Test void transferNeverNegative() {
        assertEquals(0, SafeMath.transfer(-10, 50, 50));
        assertEquals(7, SafeMath.transfer(7, 50, 100));
        assertEquals(3, SafeMath.transfer(70, 3, 100));
    }

    @Test void clampOrdersBounds() {
        assertEquals(5, SafeMath.clamp(9, 0, 5));
        assertEquals(5, SafeMath.clamp(9, 5, 0));
    }
}
