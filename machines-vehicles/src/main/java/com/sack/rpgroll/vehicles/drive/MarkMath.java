package com.sack.rpgroll.vehicles.drive;

import java.util.ArrayList;
import java.util.List;

/** Las cuentas de una raya: un tramo recto que empieza en un punto y va hacia {@code yaw}. */
public final class MarkMath {
    private MarkMath() {}

    /** De dónde a dónde pasa la raya por ese bloque, en bloques desde su principio; null si no lo pisa. */
    public static double[] over(double x, double z, float yaw, double length, int bx, int bz) {
        double rad = Math.toRadians(yaw), from = 0, to = length;
        double[] at = {x, z}, way = {-Math.sin(rad), Math.cos(rad)};
        int[] low = {bx, bz};
        for (int i = 0; i < 2; i++) {
            if (Math.abs(way[i]) < 1e-6) {
                if (at[i] < low[i] || at[i] >= low[i] + 1) return null;
                continue;
            }
            double a = (low[i] - at[i]) / way[i], b = (low[i] + 1 - at[i]) / way[i];
            from = Math.max(from, Math.min(a, b));
            to = Math.min(to, Math.max(a, b));
        }
        return to - from > 1e-3 ? new double[] {from, to} : null;
    }

    /** Lo que queda de una raya al quitarle un trozo: cero, uno o dos tramos, sin los que no llegan a verse. */
    public static List<double[]> without(double length, double from, double to) {
        List<double[]> out = new ArrayList<>();
        if (from > .25) out.add(new double[] {0, from});
        if (length - to > .25) out.add(new double[] {to, length});
        return out;
    }

    /** Si el punto ya está sobre esa raya, y va en su misma dirección o en la contraria. En las puntas no: ahí se empalma. */
    public static boolean along(double x, double z, float yaw, double length, double px, double pz, float way) {
        double rad = Math.toRadians(yaw), fx = -Math.sin(rad), fz = Math.cos(rad), t = (px - x) * fx + (pz - z) * fz;
        double off = Math.abs(ArmMath.off(yaw, way));
        return t > .3 && t < length - .3 && Math.abs((px - x) * fz - (pz - z) * fx) < .2 && Math.min(off, 180 - off) < 20;
    }
}
