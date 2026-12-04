package com.sack.rpgroll.common.combat;

import org.bukkit.entity.Entity;

/**
 * Lo fuerte que es el golpe cuerpo a cuerpo en curso. RPGRoll-Combat lo fija mientras da un golpe y quien suma
 * daño plano por el arma (RPGRoll-Items) lo multiplica por {@link #scale}: así un ataque rápido de un combo no
 * suma el bono entero. Sin Combat siempre vale 1. Solo en el hilo principal.
 */
public final class MeleeHit {

    private static Entity attacker;
    private static Entity target;
    private static double scale = 1;
    private static boolean extra;

    private MeleeHit() {
    }

    /** Multiplicador del golpe que {@code by} le está dando a {@code to}; 1 si no hay ninguno. */
    public static double scale(Entity by, Entity to) {
        return by != null && by == attacker && to == target ? scale : 1;
    }

    /** Si el golpe en curso es a uno de los objetivos de más de un ataque en área: el arma ya se gastó con el principal. */
    public static boolean isExtraTarget(Entity by, Entity to) {
        return by != null && by == attacker && to == target && extra;
    }

    public static void during(Entity by, Entity to, double hitScale, boolean extraTarget, Runnable hit) {
        attacker = by;
        target = to;
        scale = hitScale;
        extra = extraTarget;
        try {
            hit.run();
        } finally {
            attacker = null;
            target = null;
            scale = 1;
            extra = false;
        }
    }
}
