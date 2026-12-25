package com.sack.rpgroll.utilities.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Las caras van como en {@code Faces}: N, S, E, W, arriba y abajo. */
class FrontTest {
    @Test void whereThePlayerLooks() {
        assertEquals(1, Front.of(0, 0));
        assertEquals(3, Front.of(90, 0));
        assertEquals(0, Front.of(180, 0));
        assertEquals(0, Front.of(-180, 0));
        assertEquals(2, Front.of(-90, 0));
        assertEquals(2, Front.of(270, 0));
        assertEquals(1, Front.of(44, 30));
        assertEquals(3, Front.of(46, 30));
        assertEquals(4, Front.of(123, -60));
        assertEquals(5, Front.of(123, 60));
        assertEquals(1, Front.of(0, -49));
    }

    /** El cliente da media vuelta al modelo de un ItemDisplay: su frente queda a la espalda de donde mira la entidad. */
    @Test void turnOfTheModel() {
        assertEquals(0, Front.yaw(0));
        assertEquals(180, Front.yaw(1));
        assertEquals(90, Front.yaw(2));
        assertEquals(270, Front.yaw(3));
        assertEquals(90, Front.pitch(4));
        assertEquals(-90, Front.pitch(5));
        assertEquals(0, Front.pitch(2));
        for (int face = 0; face < 4; face++) assertEquals(face, Front.of(Front.yaw(face) + 180, 0));
    }
}
