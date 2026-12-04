package com.sack.rpgroll.combat.engine;

import org.bukkit.util.Vector;

/** Ángulos en el plano del suelo. */
public final class Facing {

    /** Grados a cada lado de la espalda que cuentan como espalda. */
    private static final double BACK = 60;

    private Facing() {
    }

    /** Grados entre hacia dónde se mira y dónde está {@code to}; 0 si está justo encima o debajo. */
    public static double angle(Vector look, Vector from, Vector to) {

        double x = to.getX() - from.getX();
        double z = to.getZ() - from.getZ();
        if (Math.hypot(x, z) < 1e-6 || Math.hypot(look.getX(), look.getZ()) < 1e-6) {
            return 0;
        }
        double cross = look.getX() * z - look.getZ() * x;
        double dot = look.getX() * x + look.getZ() * z;
        return Math.toDegrees(Math.abs(Math.atan2(cross, dot)));
    }

    /** Si el atacante está a la espalda del objetivo, que mira hacia {@code targetLook}. */
    public static boolean behind(Vector attacker, Vector target, Vector targetLook) {
        return angle(targetLook, target, attacker) >= 180 - BACK;
    }
}
