package com.sack.rpgroll.vehicles.drive;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DigMathTest {
    @Test void energyFollowsTheHardness() {
        assertEquals(250, DigMath.energy(1.5, 1));
        assertEquals(500, DigMath.energy(3, 1));
        assertEquals(75, DigMath.energy(.4, 1)); // netherrack: el mínimo
        assertEquals(3000, DigMath.energy(50, 1)); // obsidiana: el tope
        assertEquals(313, DigMath.energy(1.5, 1.25));
    }

    @Test void stoneTakesFiveTicksAtFourPerSecond() {
        assertEquals(1, DigMath.progress(1.5, 4) * 5, 1e-9);
        assertEquals(1, DigMath.progress(3, 4) * 10, 1e-9);
        assertEquals(DigMath.progress(.5, 4), DigMath.progress(0, 4)); // lo muy blando no es instantáneo
    }
}
