package com.sack.rpgroll.combat.model;

/**
 * La guardia de una familia ({@code guard:} en {@code combos/<familia>.yml}).
 *
 * @param reduction   parte del daño que para un arma (1 = todo). Los escudos paran lo que diga su ítem
 * @param angle       grados delante del jugador que cubre un arma, en total (180 = la mitad de delante)
 * @param stamina     multiplica lo que cuesta cada golpe parado
 * @param parryWindow ticks desde que la guardia funciona en los que un golpe es un parry; 0 = sin parry
 * @param raiseTicks  ticks desde el clic hasta que la guardia funciona (solo armas y escudos propios)
 * @param axeDisable  multiplica el tiempo que un hacha deja desactivado un escudo propio
 */
public record Guard(double reduction, double angle, double stamina, int parryWindow, int raiseTicks,
        double axeDisable) {

    public static final Guard DEFAULT = new Guard(0.5, 180, 1, 5, 2, 1);

    /** Si un golpe que llega a {@code degrees} grados de donde mira el jugador entra en la guardia de un arma. */
    public boolean covers(double degrees) {
        return degrees <= angle / 2;
    }
}
