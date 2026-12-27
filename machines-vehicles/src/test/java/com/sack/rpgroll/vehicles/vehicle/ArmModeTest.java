package com.sack.rpgroll.vehicles.vehicle;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ArmModeTest {
    /** Comparte el número con la mirada y las luces: ninguno puede pisar a otro. */
    @Test void theModeLivesWithTheOtherOptions() {
        int others = Vehicle.LOOK | Vehicle.LIGHTS_ON | Vehicle.LIGHTS_OFF;
        for (ArmMode m : ArmMode.values()) {
            assertEquals(m, ArmMode.of(m.in(others)));
            assertEquals(others, m.in(others) & others);
            assertEquals(ArmMode.BITE, ArmMode.of(ArmMode.BITE.in(m.in(others))));
        }
        assertEquals(ArmMode.BITE, ArmMode.of(others));
    }

    @Test void theyGoRound() {
        assertEquals(ArmMode.BITE, ArmMode.HAUL.step(1));
        assertEquals(ArmMode.HAUL, ArmMode.BITE.step(-1));
    }
}
