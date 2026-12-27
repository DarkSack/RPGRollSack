package com.sack.rpgroll.vehicles.vehicle;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ViewModeTest {
    /** Comparte entero con el brazo, las luces y la bomba: cambiar la vista no los toca. */
    @Test void keepsTheOtherOptions() {
        int others = ArmMode.LEVERS.in(Vehicle.LOOK | Vehicle.LIGHTS_OFF | Vehicle.PUMP_OUT);
        for (ViewMode m : ViewMode.values()) {
            int options = m.in(ViewMode.FULL.in(others));
            assertEquals(m, ViewMode.of(options));
            assertEquals(others, ViewMode.CAB.in(options));
            assertEquals(m, m.step(1).step(-1));
        }
    }
}
