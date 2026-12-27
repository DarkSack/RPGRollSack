package com.sack.rpgroll.vehicles.drive;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ArmMathTest {
    @Test void theTipGetsWhereItIsSentAndTheElbowGoesUp() {
        for (double r = 1.2; r <= 6; r += .4) {
            for (double h = -4; h <= 3; h += .5) {
                if (Math.hypot(r, h) > 6.3 || Math.hypot(r, h) < 1) continue;
                ArmMath.Pose p = ArmMath.reach(3.6, 2.8, r, h);
                assertEquals(r, p.elbowR() + 2.8 * Math.cos(p.stick()), 1e-6);
                assertEquals(h, p.elbowH() + 2.8 * Math.sin(p.stick()), 1e-6);
                assertTrue(p.boom() > Math.atan2(h, r) - 1e-9);
            }
        }
    }

    @Test void outOfReachItStretchesTowardsIt() {
        ArmMath.Pose p = ArmMath.reach(3.6, 2.8, 30, 0);
        assertEquals(6.38, p.tipR(), .01);
        assertFalse(Double.isNaN(ArmMath.reach(3.6, 2.8, 0, 0).boom()));
    }

    @Test void theCableReachesTheBucket() {
        ArmMath.Pose p = ArmMath.cable(8, 9, -5);
        assertEquals(9, p.elbowR() + p.stickLength() * Math.cos(p.stick()), 1e-6);
        assertEquals(-5, p.elbowH() + p.stickLength() * Math.sin(p.stick()), 1e-6);
    }

    /** Con la pluma a un lado de la cabina, el brazo acaba sobre el bloque y no al lado. */
    @Test void anOffsetArmStillPointsAtTheBlock() {
        double side = .72, far = 5, yaw = 30, turned = Math.toRadians(ArmMath.turret(yaw, side, far)), r = Math.sqrt(far * far - side * side);
        double x = Math.cos(turned) * side - Math.sin(turned) * r, z = Math.sin(turned) * side + Math.cos(turned) * r;
        assertEquals(-Math.sin(Math.toRadians(yaw)) * far, x, 1e-9);
        assertEquals(Math.cos(Math.toRadians(yaw)) * far, z, 1e-9);
    }

    @Test void lookingDownLowersTheLevers() {
        assertEquals(1.5, ArmMath.height(0, 6), 1e-9);
        assertEquals(4.2, ArmMath.height(-90, 6), 1e-9);
        assertEquals(-3.6, ArmMath.height(80, 6), 1e-9);
        for (int p = -90; p < 90; p++) assertTrue(ArmMath.height(p + 1, 6) <= ArmMath.height(p, 6));
    }

    @Test void theShortWayRound() {
        assertEquals(20, ArmMath.off(170, -170), 1e-9);
        assertEquals(-20, ArmMath.off(-170, 170), 1e-9);
        assertEquals(90, ArmMath.off(-720, 90), 1e-9);
    }
}
