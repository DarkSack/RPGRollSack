package com.sack.rpgroll.vehicles.drive;

import com.sack.rpgroll.vehicles.def.Work;

/** Un brazo de dos tramos en su plano: r hacia delante y h hacia arriba, desde el pie de la pluma. Ángulos en radianes, hacia arriba. */
public final class ArmMath {
    /** Dónde queda el codo y la punta, el ángulo de cada tramo y cuánto mide el segundo. */
    public record Pose(double boom, double stick, double elbowR, double elbowH, double tipR, double tipH, double stickLength) {}

    private static final double CRANE = Math.toRadians(42);

    private ArmMath() {}

    /** Lleva la punta a (r, h), o lo más cerca que llegue, con el codo hacia arriba. */
    public static Pose reach(double boom, double stick, double r, double h) {
        double d = Math.hypot(r, h), most = boom + stick - .02, least = Math.abs(boom - stick) + .02;
        double k = d < 1e-6 ? 0 : Math.clamp(d, least, most) / d;
        double tr = d < 1e-6 ? least : r * k, th = h * k;
        d = Math.hypot(tr, th);
        double a = Math.atan2(th, tr) + Math.acos(Math.clamp((boom * boom + d * d - stick * stick) / (2 * boom * d), -1, 1));
        double er = boom * Math.cos(a), eh = boom * Math.sin(a);
        return new Pose(a, Math.atan2(th - eh, tr - er), er, eh, tr, th, stick);
    }

    /** Una pluma quieta con el cubo colgado de un cable que se estira. */
    public static Pose cable(double boom, double r, double h) {
        double er = boom * Math.cos(CRANE), eh = boom * Math.sin(CRANE);
        return new Pose(CRANE, Math.atan2(h - eh, r - er), er, eh, r, h, Math.max(.1, Math.hypot(r - er, h - eh)));
    }

    /** Una pluma recta con el segundo tramo que sale del primero. */
    public static Pose telescope(double boom, double r, double h) {
        double a = Math.atan2(h, r), d = Math.max(boom + .1, Math.hypot(r, h));
        return new Pose(a, a, boom * Math.cos(a), boom * Math.sin(a), d * Math.cos(a), d * Math.sin(a), d - boom);
    }

    /** Un mástil: la punta sube hasta {@code high} y sale hasta {@code out}; el segundo tramo sube la mitad. */
    public static Pose mast(double out, double high, double r, double h) {
        double tr = Math.clamp(r, 0, out), th = Math.clamp(h, 0, high);
        return new Pose(0, 0, 0, th / 2, tr, th, high);
    }

    /** Una grúa: la pluma se inclina hasta tener la punta encima y el cable cuelga recto. */
    public static Pose crane(double boom, double r, double h) {
        double tr = Math.clamp(r, .2 * boom, .985 * boom), a = Math.acos(tr / boom), top = boom * Math.sin(a), th = Math.min(h, top - .5);
        return new Pose(a, -Math.PI / 2, tr, top, tr, th, top - th);
    }

    /** Una pluma plana, o un puente: el carro va a {@code r} y el cable cuelga recto. */
    public static Pose trolley(double least, double most, double r, double h) {
        double tr = Math.clamp(r, least, most), th = Math.min(h, -.5);
        return new Pose(0, -Math.PI / 2, tr, 0, tr, th, -th);
    }

    /** Lo más cerca del mástil que llega el carro. */
    public static final double NEAREST = 1.5;

    /** Si el gancho llega a (r, h); con un puente, {@code side} y {@code along} dicen dónde está r. */
    public static boolean hangs(Work.Shape shape, double boom, double stick, double r, double h, double side, double along) {
        double top = shape == Work.Shape.CRANE ? r > boom ? -1e9 : boom * Math.sin(Math.acos(Math.min(1, r / boom))) : 0;
        if (h > top - .5 || top - h > stick) return false;
        return switch (shape) {
            case CRANE -> r >= .2 * boom && r <= .985 * boom;
            case JIB -> r >= NEAREST && r <= boom;
            default -> Math.abs(side) <= boom && Math.abs(along) <= boom;
        };
    }

    /**
     * Hacia dónde tiene que girar una torreta con el brazo a {@code side} bloques de su centro para que el brazo apunte a {@code yaw}.
     */
    public static double turret(double yaw, double side, double distance) {
        return yaw + Math.toDegrees(Math.asin(Math.clamp(side / Math.max(distance, 1e-6), -1, 1)));
    }

    /** A qué altura sobre el suelo va la punta según lo que baja la mirada (en grados, hacia abajo positivo), con un brazo de ese alcance. */
    public static double height(double pitch, double reach) {
        double up = .7 * reach, level = Math.min(1.5, up);
        return pitch < 0 ? level + (up - level) * Math.min(1, -pitch / 45) : level - (level + .6 * reach) * Math.min(1, pitch / 60);
    }

    /** Lo que falta para llegar de un ángulo a otro, por el lado corto. */
    public static double off(double from, double to) {
        return ((to - from) % 360 + 540) % 360 - 180;
    }
}
