package com.sack.rpgroll.vehicles.drive;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuarryTest {
    private static Quarry pit(float yaw) { return Quarry.of(new Fan(10.5, -3.5, yaw, 16, 3, 8), 4, 2.5, 3); }

    @Test void everyColumnIsFoundBackWhateverItFaces() {
        for (float yaw : new float[] {0, 90, 180, -90}) {
            Quarry q = pit(yaw);
            assertEquals(16 * 25, q.columns());
            for (int c = 0; c < q.columns(); c++) assertEquals(c, q.at(q.x(c), q.z(c)));
            assertEquals(-1, q.at(10, -4)); // donde aparca no se toca
        }
        assertEquals(-4 + 3, pit(0).z(0)); // hacia el sur, y sin quitarle el suelo
        assertEquals(10 - 3, pit(90).x(0)); // hacia el oeste
    }

    @Test void theRampGoesDownOneBlockEveryTwoAndReachesTheBottom() {
        Quarry q = pit(0);
        int[] floor = new int[16];
        for (int row = 0; row < 16; row++) {
            int middle = row * 25 + 12;
            for (int layer = 1; layer <= 4; layer++) if (q.digs(middle, layer)) floor[row] = layer;
            assertTrue(row == 0 || floor[row] - floor[row - 1] <= 1);
            assertTrue(q.digs(row * 25, 4)); // a los lados, hasta el fondo desde la primera fila
            assertFalse(q.digs(row * 25, 5));
            assertTrue(q.digs(middle, 0)); // lo que sobresale, también encima de la rampa
        }
        assertEquals(0, floor[0]);
        assertEquals(4, floor[15]);
    }

    @Test void theDeepestStillLeavesRoomAtTheBottom() {
        assertEquals(6, Quarry.deepest(16, 2.5, 3));
        assertEquals(3, Quarry.deepest(16, 3.2, 3.9)); // la grande necesita una rampa más suave
        assertEquals(1, Quarry.deepest(8, 4, 9));
    }
}
