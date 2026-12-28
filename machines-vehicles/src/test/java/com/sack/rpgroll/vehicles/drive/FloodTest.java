package com.sack.rpgroll.vehicles.drive;

import com.sack.rpgroll.vehicles.drive.Flood.Spot;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FloodTest {
    /** Un mapa: # no se pasa, un número es la altura, S la salida y X la meta (altura 0). */
    private static List<Spot> path(String... rows) {
        Spot[] ends = new Spot[2];
        for (int z = 0; z < rows.length; z++) for (int x = 0; x < rows[z].length(); x++) {
            if (rows[z].charAt(x) == 'S') ends[0] = new Spot(x, 0, z);
            if (rows[z].charAt(x) == 'X') ends[1] = new Spot(x, 0, z);
        }
        Flood f = new Flood(ends[0], (x, z, y) -> {
            if (z < 0 || z >= rows.length || x < 0 || x >= rows[z].length() || rows[z].charAt(x) == '#') return Flood.NONE;
            int top = Character.isDigit(rows[z].charAt(x)) ? rows[z].charAt(x) - '0' : 0;
            return Math.abs(top - y) > 1 ? Flood.NONE : top;
        }, s -> ends[1] != null && s.x() == ends[1].x() && s.z() == ends[1].z());
        for (int i = 0; !f.step(3); i++) assertTrue(i < 1000);
        return f.path();
    }

    @Test void itGoesAroundAWallWithoutCuttingItsCorner() {
        List<Spot> p = path(
                "S0#00",
                "00#00",
                "00#0X",
                "00000");
        assertEquals(new Spot(4, 0, 2), p.getLast());
        assertTrue(p.contains(new Spot(2, 0, 3)));
        assertTrue(p.contains(new Spot(1, 0, 3)) && p.contains(new Spot(3, 0, 3)), p.toString()); // ni antes ni después en diagonal
    }

    @Test void itClimbsOneBlockButNotTwo() {
        assertEquals(List.of(0, 1, 2, 1, 0), path("S0121X").stream().map(Spot::y).toList());
        assertNull(path("S02X"));
    }

    @Test void withoutAWayItEnds() {
        assertNull(path("S#X"));
        assertNull(path("S00"));
        assertEquals(1, path("SX").size());
    }

    @Test void itTakesTheShortestWay() {
        assertEquals(4, path(
                "S0000",
                "00000",
                "00000",
                "00000",
                "0000X").size());
    }
}
