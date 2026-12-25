package com.sack.rpgroll.combat.model;

import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

/**
 * El volumen de un golpe. Geometría pura contra la caja de una entidad; la línea de visión y quién cuenta
 * como objetivo se miran aparte.
 *
 * @param reach  alcance en bloques; en {@code SLAM}, la distancia del atacante al centro del golpe
 * @param angle  grados del sector ({@code ARC}); 360 es un giro
 * @param radius grosor ({@code THRUST}) o radio ({@code SLAM})
 * @param height alto del corte ({@code ARC})
 */
public record HitShape(Type type, double reach, double angle, double radius, double height) {

    public enum Type { ARC, THRUST, SLAM }

    /** Con más inclinación, el plano de un corte se iría al infinito al mirar al suelo o al cielo. */
    private static final double MAX_SLOPE = Math.tan(Math.toRadians(50));

    public static HitShape arc(double reach, double angle, double height) {
        return new HitShape(Type.ARC, reach, angle, 0, height);
    }

    public static HitShape thrust(double reach, double radius) {
        return new HitShape(Type.THRUST, reach, 0, radius, 0);
    }

    public static HitShape slam(double reach, double radius) {
        return new HitShape(Type.SLAM, reach, 0, radius, 0);
    }

    /** La misma forma con el alcance multiplicado. */
    public HitShape scaled(double factor) {
        return new HitShape(type, reach * factor, angle, radius, height);
    }

    /** Distancia máxima a la que puede haber un objetivo. */
    public double bound() {
        return reach + radius;
    }

    /**
     * @param direction hacia dónde mira el atacante, normalizada
     * @param margin    bloques que se añaden a la caja del objetivo
     */
    public boolean hits(Vector eye, Vector feet, Vector direction, BoundingBox target, double margin) {
        BoundingBox box = target.clone().expand(margin);
        return switch (type) {
            case ARC -> arcHits(eye, direction, box);
            case THRUST -> thrustHits(eye, direction, box);
            case SLAM -> closest(box, slamCenter(feet, direction)).distanceSquared(slamCenter(feet, direction))
                    <= radius * radius;
        };
    }

    /** El punto del suelo donde cae un {@code SLAM}. */
    public Vector slamCenter(Vector feet, Vector direction) {
        Vector flat = new Vector(direction.getX(), 0, direction.getZ());
        return flat.lengthSquared() < 1e-6 ? feet.clone() : feet.clone().add(flat.normalize().multiply(reach));
    }

    private boolean thrustHits(Vector eye, Vector direction, BoundingBox box) {
        BoundingBox thick = box.expand(radius);
        return thick.contains(eye) || thick.rayTrace(eye, direction, reach) != null;
    }

    private boolean arcHits(Vector eye, Vector direction, BoundingBox box) {

        Vector near = closest(box, eye);
        double flatX = near.getX() - eye.getX();
        double flatZ = near.getZ() - eye.getZ();
        double flatDistance = Math.hypot(flatX, flatZ);

        if (flatDistance > reach) {
            return false;
        }
        // Lo que está en la mira siempre entra: el plano del corte no llega a lo que queda casi encima o debajo.
        if (box.rayTrace(eye, direction, reach) != null) {
            return true;
        }

        double flatLook = Math.hypot(direction.getX(), direction.getZ());
        double slope = flatLook < 1e-6 ? Math.copySign(MAX_SLOPE, direction.getY())
                : Math.clamp(direction.getY() / flatLook, -MAX_SLOPE, MAX_SLOPE);

        // El corte pasa a la altura del pecho y sigue la inclinación de la mirada.
        double plane = eye.getY() - 0.4 + slope * Math.max(flatDistance, 0.5);
        if (box.getMaxY() < plane - height / 2 || box.getMinY() > plane + height / 2) {
            return false;
        }

        // Encima del atacante, mirando en vertical o en un giro no hay ángulo que medir.
        if (flatDistance < 1e-6 || flatLook < 1e-6 || angle >= 360) {
            return true;
        }

        double half = Math.toRadians(angle / 2);
        // Un cuerpo ancho puede entrar en el sector por un lado aunque su punto más cercano quede fuera.
        Vector onRay = closest(box, eye.clone().add(direction.clone().multiply(flatDistance / flatLook)));
        return within(direction, flatX, flatZ, half)
                || within(direction, box.getCenterX() - eye.getX(), box.getCenterZ() - eye.getZ(), half)
                || within(direction, onRay.getX() - eye.getX(), onRay.getZ() - eye.getZ(), half);
    }

    private static boolean within(Vector direction, double x, double z, double half) {
        double cross = direction.getX() * z - direction.getZ() * x;
        double dot = direction.getX() * x + direction.getZ() * z;
        return Math.abs(Math.atan2(cross, dot)) <= half;
    }

    private static Vector closest(BoundingBox box, Vector point) {
        return new Vector(
                Math.clamp(point.getX(), box.getMinX(), box.getMaxX()),
                Math.clamp(point.getY(), box.getMinY(), box.getMaxY()),
                Math.clamp(point.getZ(), box.getMinZ(), box.getMaxZ()));
    }
}
