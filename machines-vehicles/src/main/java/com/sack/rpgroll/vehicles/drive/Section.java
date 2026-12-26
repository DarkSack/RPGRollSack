package com.sack.rpgroll.vehicles.drive;

import java.util.ArrayList;
import java.util.List;

/** Los bloques que el taladro tiene delante. */
public final class Section {
    public record Cell(int x, int y, int z) {}

    /** Fino, para no saltarse la esquina de un bloque en diagonal: el cuerpo se atascaría en ella. */
    private static final double STEP = .1;

    private Section() {}

    /**
     * Las capas de bloques delante del vehículo, de la más cercana a la más lejana y sin repetir. Cada capa es el ancho del
     * túnel, un poco menos para no morder la pared de al lado, y nunca más estrecha que el cuerpo.
     *
     * @param y el suelo del vehículo
     */
    public static List<List<Cell>> layers(double x, double y, double z, float yaw, double start, double reach, int width, int height) {
        double rad = Math.toRadians(yaw), fx = -Math.sin(rad), fz = Math.cos(rad);
        double half = width / 2.0 - .05;
        int across = Math.max(2, (int) Math.ceil(half * 2 / STEP));
        List<List<Cell>> out = new ArrayList<>();
        java.util.Set<Cell> seen = new java.util.HashSet<>();
        for (double d = start; d <= reach + 1e-9; d += STEP) {
            List<Cell> layer = new ArrayList<>();
            for (int i = 0; i <= across; i++) {
                double s = -half + 2 * half * i / across;
                for (int h = 0; h < height; h++) {
                    Cell c = new Cell((int) Math.floor(x + fx * d - fz * s), (int) Math.floor(y + .55 + h), (int) Math.floor(z + fz * d + fx * s));
                    if (seen.add(c)) layer.add(c);
                }
            }
            if (!layer.isEmpty()) out.add(layer);
        }
        return out;
    }
}
