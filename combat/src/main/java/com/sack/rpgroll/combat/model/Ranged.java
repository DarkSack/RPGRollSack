package com.sack.rpgroll.combat.model;

/**
 * Cómo dispara una familia de arcos o ballestas: Combat ajusta el disparo vanilla, no lo sustituye.
 *
 * @param drawTicks ticks tensando para la potencia completa (el arco vanilla, 20); las ballestas no lo usan
 * @param damage    multiplica el daño base de la flecha; la velocidad también lo sube, como en vanilla
 * @param velocity  multiplica la velocidad de la flecha
 * @param pierce    entidades de más que atraviesa
 * @param stamina   lo que cuesta cada disparo
 */
public record Ranged(int drawTicks, double damage, double velocity, int pierce, double stamina) {

    public Ranged {
        if (drawTicks < 1 || damage <= 0 || velocity <= 0 || pierce < 0 || stamina < 0) {
            throw new IllegalArgumentException("draw-ticks va desde 1, damage y velocity tienen que ser mayores que 0 "
                    + "y pierce y stamina no pueden ser negativos");
        }
    }

    /** Potencia del disparo tras tensar {@code ticks}, con la curva del arco vanilla escalada a {@code drawTicks}. */
    public double power(int ticks) {
        double f = Math.min(1, Math.max(0, (double) ticks / drawTicks));
        return Math.min(1, (f * f + 2 * f) / 3);
    }
}
