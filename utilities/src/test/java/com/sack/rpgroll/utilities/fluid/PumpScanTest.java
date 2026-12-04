package com.sack.rpgroll.utilities.fluid;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PumpScanTest {
    private static long distance(int[] o) {
        return (long) o[0] * o[0] + (long) o[1] * o[1] + (long) o[2] * o[2];
    }

    @Test void nearestFirst() {
        List<int[]> o = PumpScan.offsets(3, 5);
        assertArrayEquals(new int[] {0, 0, 0}, o.get(0));
        for (int i = 1; i < o.size(); i++) {
            int[] a = o.get(i - 1);
            int[] b = o.get(i);
            assertTrue(distance(a) <= distance(b));
            if (distance(a) == distance(b)) { // en un empate: y, x, z
                int c = a[1] != b[1] ? Integer.compare(a[1], b[1]) : a[0] != b[0] ? Integer.compare(a[0], b[0])
                        : Integer.compare(a[2], b[2]);
                assertTrue(c < 0);
            }
        }
        assertArrayEquals(new int[] {0, -1, 0}, o.get(1));
    }

    @Test void cachedBySize() {
        assertSame(PumpScan.offsets(2, 3), PumpScan.offsets(2, 3));
        assertNotSame(PumpScan.offsets(2, 3), PumpScan.offsets(3, 2));
    }

    @Test void areaSize() {
        List<int[]> o = PumpScan.offsets(8, 16);
        assertEquals(17 * 17 * 17, o.size());
        Set<List<Integer>> seen = new HashSet<>();
        for (int[] p : o) {
            assertTrue(Math.abs(p[0]) <= 8 && Math.abs(p[2]) <= 8 && p[1] <= 0 && p[1] >= -16);
            assertTrue(seen.add(List.of(p[0], p[1], p[2])));
        }
    }
}
