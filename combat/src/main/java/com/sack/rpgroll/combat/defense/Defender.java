package com.sack.rpgroll.combat.defense;

import org.bukkit.util.Vector;

/** Lo que hay que recordar de la defensa de un jugador. Sin Bukkit: se le dicen las teclas, los clics y los ticks. */
public final class Defender {

    /** Hacia dónde esquiva, según la tecla que se tocó dos veces. */
    public enum Side {
        LEFT, RIGHT, BACK;

        /** Vector unitario en el suelo; {@code yaw} como el de Bukkit (0 = sur, 90 = oeste). */
        public Vector direction(float yaw) {
            double rad = Math.toRadians(yaw);
            double fx = -Math.sin(rad);
            double fz = Math.cos(rad);
            // «+ 0.0» para no dejar ceros negativos.
            return switch (this) {
                case RIGHT -> new Vector(-fz + 0.0, 0, fx + 0.0);
                case LEFT -> new Vector(fz + 0.0, 0, -fx + 0.0);
                case BACK -> new Vector(-fx + 0.0, 0, -fz + 0.0);
            };
        }
    }

    private static final long NEVER = Long.MIN_VALUE / 2;

    private final boolean[] held = new boolean[Side.values().length];
    private final long[] lastTap = {NEVER, NEVER, NEVER};

    private long dodgeReady = NEVER;
    private long invulnerableUntil = NEVER;
    private boolean perfectLeft;

    private long lastRaise = NEVER;
    private long previousRaise = NEVER;

    /**
     * Las teclas de movimiento cambiaron.
     *
     * @return el lado tocado dos veces en {@code window} ticks, o null
     */
    public Side input(boolean left, boolean right, boolean back, long tick, int window) {

        boolean[] now = {left, right, back};
        Side tapped = null;
        for (Side side : Side.values()) {
            int i = side.ordinal();
            if (now[i] && !held[i]) {
                if (tick - lastTap[i] <= window) {
                    lastTap[i] = NEVER;
                    tapped = tapped == null ? side : tapped;
                } else {
                    lastTap[i] = tick;
                }
            }
            held[i] = now[i];
        }
        return tapped;
    }

    /** Si ya pasó la recarga de la última esquiva. */
    public boolean ready(long tick) {
        return tick >= dodgeReady;
    }

    /** Esquiva si ya pasó la recarga. */
    public boolean dodge(long tick, int cooldown, int invulnerableTicks) {
        if (!ready(tick)) {
            return false;
        }
        dodgeReady = tick + cooldown;
        invulnerableUntil = tick + invulnerableTicks - 1;
        perfectLeft = true;
        return true;
    }

    public boolean invulnerable(long tick) {
        return tick <= invulnerableUntil;
    }

    /** Un golpe esquivado: la primera vez de cada esquiva es la perfecta. */
    public boolean perfect() {
        boolean first = perfectLeft;
        perfectLeft = false;
        return first;
    }

    /** Levantó la guardia (un clic derecho con ella). */
    public void raise(long tick) {
        if (tick != lastRaise) {
            previousRaise = lastRaise;
            lastRaise = tick;
        }
    }

    /** Si la guardia que levantó por última vez tiene parry: no la levantó justo después de la anterior. */
    public boolean parryAllowed(int recharge) {
        return lastRaise - previousRaise >= recharge;
    }
}
