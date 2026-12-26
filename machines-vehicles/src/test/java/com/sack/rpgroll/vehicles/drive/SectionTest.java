package com.sack.rpgroll.vehicles.drive;

import com.sack.rpgroll.vehicles.drive.Section.Cell;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SectionTest {
    private static Set<Cell> all(double x, double z, float yaw) {
        Set<Cell> out = new HashSet<>();
        Section.layers(x, 64, z, yaw, 1.05, 2.4, 2, 2).forEach(out::addAll);
        return out;
    }

    @Test void centredOnABlockEdgeItDigsTwoByTwo() {
        List<List<Cell>> layers = Section.layers(0, 64, 0, 0, 1.05, 1.1, 2, 2);
        assertEquals(1, layers.size());
        assertEquals(Set.of(new Cell(-1, 64, 1), new Cell(0, 64, 1), new Cell(-1, 65, 1), new Cell(0, 65, 1)), new HashSet<>(layers.getFirst()));
    }

    @Test void theNearestLayerComesFirst() {
        List<List<Cell>> layers = Section.layers(0, 64, 0, 0, 1.05, 2.4, 2, 2);
        assertEquals(1, layers.getFirst().getFirst().z());
        assertEquals(2, layers.getLast().getFirst().z());
    }

    /** Mire a donde mire, lo que quita deja pasar el cuerpo de 1,44 de ancho. */
    @Test void theBodyFitsInWhatItDigs() {
        for (int yaw = 0; yaw < 360; yaw += 15) {
            for (double off = 0; off < 1; off += .25) {
                Set<Cell> dug = all(off, off, yaw);
                double rad = Math.toRadians(yaw), fx = -Math.sin(rad), fz = Math.cos(rad);
                for (double d = 1.05; d <= 2.4; d += .1) {
                    for (double s = -.72; s <= .72; s += .1) {
                        Cell c = new Cell((int) Math.floor(off + fx * d - fz * s), 64, (int) Math.floor(off + fz * d + fx * s));
                        assertTrue(dug.contains(c), "yaw " + yaw + ", desplazado " + off + ": falta " + c);
                    }
                }
            }
        }
    }
}
