package com.sack.rpgroll.combat.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

class FacingTest {

    private static final Vector NORTH = new Vector(0, 0, -1);

    @Test
    void behindIsTheBackThirdOfTheTarget() {
        Vector target = new Vector(0, 64, 0);
        assertTrue(Facing.behind(new Vector(0, 64, 2), target, NORTH));
        assertTrue(Facing.behind(new Vector(1, 64, 2), target, NORTH));
        assertFalse(Facing.behind(new Vector(2, 64, 0), target, NORTH));
        assertFalse(Facing.behind(new Vector(0, 64, -2), target, NORTH));
    }

    @Test
    void heightDoesNotMatterAndStandingOnTopIsNotBehind() {
        assertTrue(Facing.behind(new Vector(0, 70, 2), new Vector(0, 64, 0), new Vector(0, -0.9, -0.1)));
        assertFalse(Facing.behind(new Vector(0, 66, 0), new Vector(0, 64, 0), NORTH));
    }

    @Test
    void angleIsMeasuredInDegreesOnTheGround() {
        assertEquals(90, Facing.angle(NORTH, new Vector(0, 0, 0), new Vector(3, 5, 0)), 1e-6);
        assertEquals(0, Facing.angle(NORTH, new Vector(0, 0, 0), new Vector(0, 5, -3)), 1e-6);
        assertEquals(0, Facing.angle(NORTH, new Vector(0, 0, 0), new Vector(0, 5, 0)), 1e-6);
    }
}
