package com.sack.rpgroll.combat.damage;

/**
 * Lo que se sabe de un golpe antes de aplicarlo. Los cuatro primeros son multiplicadores.
 *
 * @param busyOffHand  arma a dos manos con la otra mano ocupada
 * @param exhausted    sin stamina para pagar el ataque
 * @param targetIndex  0 = el objetivo principal; 1, 2… los demás
 * @param playerVictim el objetivo es un jugador
 * @param counter      multiplicador de contraataque; 1 si no lo es
 */
public record HitInput(double attack, double weapon, double charge, double backstab, boolean busyOffHand,
        boolean exhausted, int targetIndex, boolean playerVictim, double counter) {

    /** Un golpe que no es contraataque. */
    public HitInput(double attack, double weapon, double charge, double backstab, boolean busyOffHand,
                    boolean exhausted, int targetIndex, boolean playerVictim) {
        this(attack, weapon, charge, backstab, busyOffHand, exhausted, targetIndex, playerVictim, 1);
    }
}
