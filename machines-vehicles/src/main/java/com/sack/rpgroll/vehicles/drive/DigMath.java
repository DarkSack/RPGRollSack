package com.sack.rpgroll.vehicles.drive;

/** Lo que cuesta y lo que tarda un bloque. Todo se mide contra la piedra. */
public final class DigMath {
    public static final double STONE = 1.5;
    private static final double STONE_ENERGY = 250;

    private DigMath() {}

    /** RE de un bloque con esa dureza: 250 la piedra, en proporción, de 0,3 a 12 veces. */
    public static long energy(double hardness, double factor) {
        return Math.round(STONE_ENERGY * factor * Math.clamp(hardness / STONE, .3, 12));
    }

    /** Qué parte del bloque pica en un tick, con {@code rate} bloques de piedra por segundo. Lo blando, como mucho el triple. */
    public static double progress(double hardness, double rate) {
        return rate / 20 * STONE / Math.max(STONE / 3, hardness);
    }
}
