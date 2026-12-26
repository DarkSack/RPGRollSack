package com.sack.rpgroll.vehicles.drive;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Los bloques que la herramienta tiene delante. */
public final class Section {
    public record Cell(int x, int y, int z) {}

    /** Fino, para no saltarse la esquina de un bloque en diagonal: el cuerpo se atascaría en ella. */
    private static final double STEP = .1;

    private Section() {}

    /**
     * Las columnas de bloques delante del vehículo, por capas de la más cercana a la más lejana y sin repetir. Cada capa es el ancho
     * de trabajo, un poco menos para no morder la pared de al lado.
     *
     * @param y el bloque más bajo de cada columna
     */
    public static List<List<Cell>> layers(double x, int y, double z, float yaw, double start, double reach, int width) {
        double rad = Math.toRadians(yaw), fx = -Math.sin(rad), fz = Math.cos(rad);
        double half = width / 2.0 - .05;
        int across = Math.max(2, (int) Math.ceil(half * 2 / STEP));
        List<List<Cell>> out = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (double d = start; d <= reach + 1e-9; d += STEP) {
            List<Cell> layer = new ArrayList<>();
            long last = Long.MIN_VALUE;
            for (int i = 0; i <= across; i++) {
                double s = -half + 2 * half * i / across;
                int cx = (int) Math.floor(x + fx * d - fz * s), cz = (int) Math.floor(z + fz * d + fx * s);
                long key = (long) cx << 32 | cz & 0xffffffffL;
                if (key != last && seen.add(key)) layer.add(new Cell(cx, y, cz));
                last = key;
            }
            if (!layer.isEmpty()) out.add(layer);
        }
        return out;
    }
}
