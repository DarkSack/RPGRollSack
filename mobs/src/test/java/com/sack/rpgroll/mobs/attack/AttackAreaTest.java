package com.sack.rpgroll.mobs.attack;

import com.sack.rpgroll.mobs.attack.AttackDefinition.Shape;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AttackAreaTest {

    /** En 0,64,0 mirando a +z. */
    private static AttackArea area(Shape shape, double size, double width, double angle, double inner) {
        return new AttackArea(shape, 0, 64, 0, 0, 1, size, width, angle, inner);
    }

    @Test
    void circle() {
        AttackArea area = area(Shape.CIRCLE, 5, 0, 0, 0);
        assertTrue(area.contains(0, 64, 4.9));
        assertTrue(area.contains(-4.9, 64, 0));
        assertFalse(area.contains(0, 64, 5.1));
    }

    @Test
    void coneOpensToTheFront() {
        AttackArea area = area(Shape.CONE, 6, 0, 90, 0);
        assertTrue(area.contains(2.9, 64, 3));
        assertFalse(area.contains(3.1, 64, 3));
        assertFalse(area.contains(3, 64, -3));
        assertFalse(area.contains(0, 64, 6.1));
        assertTrue(area.contains(0, 64, 0));
    }

    @Test
    void line() {
        AttackArea area = area(Shape.LINE, 10, 2, 0, 0);
        assertTrue(area.contains(0.9, 64, 9.9));
        assertFalse(area.contains(1.1, 64, 5));
        assertFalse(area.contains(0, 64, -1));
        assertFalse(area.contains(0, 64, 10.1));
    }

    @Test
    void ringIsSafeInTheMiddle() {
        AttackArea area = area(Shape.RING, 6, 0, 0, 2);
        assertFalse(area.contains(1, 64, 0));
        assertTrue(area.contains(4, 64, 0));
        assertFalse(area.contains(7, 64, 0));
    }

    @Test
    void aboveIsOut() {
        AttackArea area = area(Shape.CIRCLE, 5, 0, 0, 0);
        assertTrue(area.contains(0, 67, 0));
        assertFalse(area.contains(0, 68, 0));
        assertFalse(area.contains(0, 60, 0));
    }

    @Test
    void outlineIsOnTheEdge() {
        for (double[] point : area(Shape.CIRCLE, 5, 0, 0, 0).outline(32)) {
            assertEquals(5, Math.hypot(point[0], point[1]), 0.01);
        }
        for (double[] point : area(Shape.RING, 6, 0, 0, 2).outline(32)) {
            double distance = Math.hypot(point[0], point[1]);
            assertEquals(distance > 4 ? 6 : 2, distance, 0.01);
        }
        for (double[] point : area(Shape.LINE, 10, 2, 0, 0).outline(32)) {
            assertTrue(Math.abs(Math.abs(point[0]) - 1) < 0.01 || Math.abs(point[1]) < 0.01
                    || Math.abs(point[1] - 10) < 0.01, point[0] + "," + point[1]);
        }
        for (double[] point : area(Shape.CONE, 6, 0, 90, 0).outline(32)) {
            assertTrue(Math.abs(Math.hypot(point[0], point[1]) - 6) < 0.01
                    || Math.abs(Math.abs(point[0]) - point[1]) < 0.01, point[0] + "," + point[1]);
        }
    }

}
