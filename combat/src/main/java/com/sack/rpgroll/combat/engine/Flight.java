package com.sack.rpgroll.combat.engine;

import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** El vuelo de un arma lanzada que vuelve (el chakram): sale hasta su alcance y regresa a quien la lanzó. */
public final class Flight {

    private final Vector position;
    private final Vector direction;
    private final double speed;
    private final double reach;
    private final int maxTargets;
    private final int maxTicks;
    private final Set<UUID> hit = new HashSet<>();
    private double travelled;
    private boolean returning;
    private boolean done;
    private int ticks;

    /** @param maxTargets a cuántos puede golpear en cada sentido */
    public Flight(Vector start, Vector direction, double speed, double reach, int maxTargets) {
        this.position = start.clone();
        this.direction = direction.clone().normalize();
        this.speed = speed;
        this.reach = reach;
        this.maxTargets = maxTargets;
        // De sobra para ir y volver; si el dueño se aleja más rápido de lo que vuela, se rinde.
        this.maxTicks = (int) Math.ceil(reach / speed) * 3 + 20;
    }

    /** Avanza un tick hacia fuera o hacia {@code owner}. */
    public void step(Vector owner) {
        if (done) {
            return;
        }
        ticks++;
        if (!returning) {
            double move = Math.min(speed, reach - travelled);
            position.add(direction.clone().multiply(move));
            travelled += move;
            if (travelled >= reach - 1e-9) {
                turnBack();
            }
        } else {
            Vector toOwner = owner.clone().subtract(position);
            if (toOwner.length() <= speed) {
                position.copy(owner);
                done = true;
            } else {
                position.add(toOwner.normalize().multiply(speed));
            }
        }
        if (ticks >= maxTicks) {
            done = true;
        }
    }

    /** Empieza la vuelta: al llegar al alcance o al chocar con un bloque. Cada sentido golpea de nuevo. */
    public void turnBack() {
        if (!returning) {
            returning = true;
            hit.clear();
        }
    }

    /** Si puede golpear a {@code target} en este sentido: no le dio ya y le quedan objetivos. */
    public boolean claim(UUID target) {
        return hit.size() < maxTargets && hit.add(target);
    }

    public Vector position() {
        return position.clone();
    }

    public boolean returning() {
        return returning;
    }

    public boolean done() {
        return done;
    }
}
