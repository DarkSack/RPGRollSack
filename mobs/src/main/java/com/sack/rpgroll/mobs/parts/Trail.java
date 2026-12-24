package com.sack.rpgroll.mobs.parts;

import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Optional;

/** Por dónde ha pasado la cabeza: las partes en cadena van por ahí, no en línea recta. */
public final class Trail {

    private static final double STEP = 0.1;
    /** Más que esto de golpe no es andar: se ha teletransportado. */
    private static final double JUMP = 6;

    private final double length;
    /** El más reciente, primero. */
    private final Deque<Vector> points = new ArrayDeque<>();

    /** @param length hasta cuántos bloques atrás se acuerda */
    public Trail(double length) {
        this.length = length;
    }

    /** Un cuerpo estirado detrás de {@code head}, que mira hacia {@code facing}. */
    public void reset(Vector head, Vector facing) {
        points.clear();
        Vector back = facing.clone().setY(0);
        back = back.lengthSquared() < 1e-6 ? new Vector(0, 0, -1) : back.normalize().multiply(-1);
        points.addLast(head.clone());
        points.addLast(head.clone().add(back.multiply(length + 1)));
    }

    /** @return false si ha saltado: hay que llamar a {@link #reset} */
    public boolean add(Vector head) {
        if (points.isEmpty()) {
            return false;
        }
        double moved = head.distance(points.getFirst());
        if (moved > JUMP) {
            points.clear();
            return false;
        }
        if (moved >= STEP) {
            points.addFirst(head.clone());
            trim();
        }
        return true;
    }

    private void trim() {
        double walked = 0;
        Vector last = null;
        for (Iterator<Vector> all = points.iterator(); all.hasNext();) {
            Vector point = all.next();
            walked += last == null ? 0 : last.distance(point);
            if (last != null && walked - last.distance(point) > length + 1) {
                all.remove();
            }
            last = point;
        }
    }

    /** El punto a esos bloques de la cabeza, siguiendo el rastro. */
    public Optional<Vector> behind(double blocks) {
        double left = blocks;
        Vector last = null;
        for (Vector point : points) {
            if (last != null) {
                double step = last.distance(point);
                if (step >= left) {
                    return Optional.of(last.clone().add(point.clone().subtract(last)
                            .multiply(step == 0 ? 0 : left / step)));
                }
                left -= step;
            }
            last = point;
        }
        return Optional.ofNullable(last).map(Vector::clone);
    }

}
