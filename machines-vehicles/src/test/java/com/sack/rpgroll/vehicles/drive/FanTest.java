package com.sack.rpgroll.vehicles.drive;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FanTest {
    private static final Fan NORTH = new Fan(10, 20, 180, 24, 5, 2), SOUTH = new Fan(10, 20, 0, 24, 5, 2);

    @Test void everyLaneStartsParkedAndEndsStraightAtItsOwnColumn() {
        for (Fan f : new Fan[] {NORTH, SOUTH}) for (int lane = 0; lane < f.lanes(); lane++) {
            assertEquals(new Fan.Pose(10, 20, f.yaw()), f.pose(lane, 0));
            Fan.Pose end = f.pose(lane, f.total(lane));
            int way = f == SOUTH ? 1 : -1; // mirando al sur, la derecha es el oeste
            assertEquals(10 - f.offset(lane) * way, end.x(), 1e-6);
            assertEquals(20 + 24 * way, end.z(), 1e-6);
            assertEquals(f.yaw(), end.yaw(), 1e-4);
        }
    }

    @Test void theRouteHasNoJumps() {
        for (int lane = 0; lane < SOUTH.lanes(); lane++) for (double s = 0; s < SOUTH.total(lane); s += .1) {
            Fan.Pose a = SOUTH.pose(lane, s), b = SOUTH.pose(lane, s + .1);
            assertTrue(Math.hypot(a.x() - b.x(), a.z() - b.z()) < .1001 && Math.abs(a.yaw() - b.yaw()) < 2.6, lane + " " + s);
        }
    }

    @Test void lanesDoNotOverlapAndFitTheLength() {
        assertEquals(java.util.List.of(0, 2, -2, 4, -4), java.util.stream.IntStream.range(0, 5).mapToObj(SOUTH::offset).toList());
        assertEquals(1, Fan.most(7, 2));
        assertEquals(3, Fan.most(8, 2));
        assertEquals(11, Fan.most(24, 2));
    }

    @Test void itFindsItsPlaceAgainAfterACut() {
        for (int lane = 0; lane < SOUTH.lanes(); lane++) {
            Fan.Pose p = SOUTH.pose(lane, 9);
            assertEquals(9, SOUTH.near(lane, p.x(), p.z()), .06);
        }
        assertEquals(-1, SOUTH.near(0, 30, 30));
    }
}
