package com.sack.rpgroll.mobs.overhaul.elite;

/** Cuántos segundos aguanta una criatura el golpe de referencia: que nada sea imposible de matar. */
public final class Endurance {

    private Endurance() {
    }

    /** Infinito si se cura más de lo que recibe. */
    public static double seconds(double health, double armor, double toughness, double resistancePercent,
            double healPerSecond, EliteRules.Limits limits) {
        double hit = limits.hit();
        // La fórmula de armadura del juego.
        double reduction = Math.min(20, Math.max(armor / 5, armor - 4 * hit / (toughness + 8))) / 25;
        double perSecond = hit * (1 - reduction) * (1 - resistancePercent / 100) * limits.hitsPerSecond()
                - healPerSecond;
        return perSecond <= 0 ? Double.POSITIVE_INFINITY : health / perSecond;
    }

}
