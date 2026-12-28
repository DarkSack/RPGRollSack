package com.sack.rpgroll.vehicles.drive;

/**
 * Una zona que se cava desde un sitio: galerías paralelas, una al lado de otra, a las que se sale en diagonal desde el punto de partida.
 * Todo es una ruta fija, así que se vuelve marcha atrás por donde se fue.
 *
 * @param yaw    hacia dónde se cava, recto
 * @param length hasta dónde llega cada galería, en bloques desde el punto de partida
 * @param lanes  cuántas galerías, impar
 * @param width  el ancho de cada una
 */
public record Fan(double x, double z, float yaw, int length, int lanes, int width) {
    public record Pose(double x, double z, float yaw) {}

    /** Por cada bloque a un lado avanza dos: con más ángulo, la máquina no podría enderezarse dentro de su propio túnel. */
    private static final int SLANT = 2;
    /** Grados que gira en lo que tarda en andar un bloque. */
    private static final double TURN = 25;
    /** Lo que la galería sigue recta después de la diagonal, como poco. */
    private static final int STRAIGHT = 4;

    /** Las galerías que caben con ese largo, siempre impares. */
    public static int most(int length, int width) { return Math.max(0, (length - STRAIGHT) / (SLANT * width)) * 2 + 1; }

    /** A cuánto queda a la derecha: 0, 1, -1, 2, -2… galerías. */
    public int offset(int lane) { return (lane + 1) / 2 * (lane % 2 == 1 ? 1 : -1) * width; }

    private double angle(int lane) { return offset(lane) == 0 ? 0 : Math.toDegrees(Math.atan(1.0 / SLANT)) * Math.signum(offset(lane)); }
    private double bend(int lane) { return Math.abs(angle(lane)) / TURN; }
    private double slant(int lane) { return Math.abs(offset(lane)) * Math.sqrt(1 + SLANT * SLANT); }

    /** Lo que mide la ruta hasta el fondo de esa galería, con sus dos giros. */
    public double total(int lane) { return bend(lane) * 2 + slant(lane) + length - Math.abs(offset(lane)) * SLANT; }

    /** Dónde está y hacia dónde mira tras recorrer {@code s} de la ruta. */
    public Pose pose(int lane, double s) {
        double bend = bend(lane), slant = slant(lane), angle = angle(lane), left = Math.clamp(s, 0, total(lane));
        if (bend > 0 && left < bend) return at(0, 0, angle * left / bend);
        left -= bend;
        double side = offset(lane), deep = Math.abs(side) * SLANT;
        if (left < slant) return at(side * left / slant, deep * left / slant, angle);
        left -= slant;
        if (bend > 0 && left < bend) return at(side, deep, angle * (1 - left / bend));
        return at(side, deep + left - bend, 0);
    }

    private Pose at(double side, double deep, double turn) {
        double rad = Math.toRadians(yaw), sin = Math.sin(rad), cos = Math.cos(rad);
        return new Pose(x - sin * deep - cos * side, z + cos * deep - sin * side, (float) (yaw + turn));
    }

    /** Por qué punto de esa ruta va lo que está en {@code px, pz}; -1 si se salió de ella. */
    public double near(int lane, double px, double pz) {
        double best = -1, least = .5 * .5;
        for (double s = total(lane); s >= 0; s -= .05) {
            Pose p = pose(lane, s);
            double d = (p.x() - px) * (p.x() - px) + (p.z() - pz) * (p.z() - pz);
            if (d < least) {
                least = d;
                best = s;
            }
        }
        return best;
    }
}
