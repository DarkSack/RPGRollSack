package com.sack.rpgroll.vehicles.drive;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DriveMathTest {
    private static double after(double speed, int throttle, int ticks) {
        for (int i = 0; i < ticks; i++) speed = DriveMath.speed(speed, throttle, 6, 2.5, 4);
        return speed;
    }

    @Test void reachesItsTopSpeedAndStaysThere() {
        assertEquals(4, after(0, 1, 20), 1e-9);
        assertEquals(6, after(0, 1, 200), 1e-9);
        assertEquals(-2.5, after(0, -1, 200), 1e-9);
    }

    @Test void brakingIsFasterThanCoasting() {
        assertTrue(after(6, -1, 5) < after(6, 0, 5));
        assertEquals(0, after(6, 0, 200));
    }

    @Test void wheelsNeedSpeedToTurnAndTracksDoNot() {
        assertEquals(0, DriveMath.turn(0, 1, 90, false));
        assertEquals(90 * .6 / 20, DriveMath.turn(0, 1, 90, true), 1e-9);
        assertEquals(90 / 20.0, DriveMath.turn(6, 1, 90, false), 1e-9);
        assertTrue(DriveMath.turn(-2.5, 1, 90, false) < 0);
    }

    @Test void turningToALookTakesTheShortWay() {
        assertTrue(DriveMath.turnTo(6, 170, -170, 90, false) > 0);
        assertTrue(DriveMath.turnTo(6, -170, 170, 90, false) < 0);
        float yaw = 0;
        for (int i = 0; i < 100; i++) yaw += (float) DriveMath.turnTo(6, yaw, 90, 90, false);
        assertEquals(90, yaw, .1);
    }
}
