package com.sack.rpgroll.vehicles.drive;

import org.bukkit.block.data.Rail;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RailsTest {
    @Test void everyShapeEndsOnTheEdgesOfItsBlock() {
        for (Rail.Shape s : Rail.Shape.values()) {
            Rails.Track t = Rails.track(4, 60, -3, s);
            for (double[] p : new double[][] {{t.ax(), t.az()}, {t.bx(), t.bz()}}) {
                double dx = Math.abs(p[0] - 4.5), dz = Math.abs(p[1] + 2.5);
                assertEquals(.5, dx + dz, 1e-9, s.name());
            }
            assertEquals(s.name().startsWith("ASCENDING") ? 1 : 0, Math.abs(t.ay() - t.by()), s.name());
        }
        assertEquals(Math.sqrt(.5), Rails.track(0, 0, 0, Rail.Shape.NORTH_EAST).length(), 1e-9);
    }

    @Test void aTelescopeIsStraightAndAMastStaysUpright() {
        ArmMath.Pose p = ArmMath.telescope(3, 4, 3);
        assertEquals(p.boom(), p.stick());
        assertEquals(2, p.stickLength(), 1e-9);
        assertEquals(4, p.tipR(), 1e-9);
        assertTrue(ArmMath.telescope(3, 1, 0).tipR() > 3); // no se mete en sí mismo
        ArmMath.Pose m = ArmMath.mast(1, 3, 5, 9);
        assertEquals(1, m.tipR());
        assertEquals(3, m.tipH());
        assertEquals(1.5, m.elbowH());
    }
}
