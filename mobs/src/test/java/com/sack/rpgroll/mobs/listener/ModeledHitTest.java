package com.sack.rpgroll.mobs.listener;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** El golpe a una criatura con modelo llega un tick tarde, con el arma descargada: se le devuelve su carga. */
class ModeledHitTest {

    /** Lo que hace el juego: el arma según la carga al cuadrado, el encantamiento en proporción. */
    private static double vanilla(double weapon, double enchant, double charge) {
        return weapon * (0.2 + 0.8 * charge * charge) + enchant * charge;
    }

    @Test
    void aChargedSwordHitsInFull() {
        assertEquals(6, ModeledHitListener.damage(vanilla(6, 0, 0.12), vanilla(6, 0, 0.12), 6, 0.12, 1), 1e-9);
    }

    @Test
    void sharpnessComesBackToo() {
        assertEquals(9, ModeledHitListener.damage(vanilla(6, 3, 0.12), vanilla(6, 3, 0.12), 6, 0.12, 1), 1e-9);
    }

    @Test
    void aHastyClickStaysWeak() {
        assertEquals(vanilla(6, 3, 0.5), ModeledHitListener.damage(vanilla(6, 3, 0.12), vanilla(6, 3, 0.12), 6, 0.12, 0.5), 1e-9);
    }

    /** Un golpe que otro plugin ha dejado por debajo de lo que da el arma no gana encantamientos negativos. */
    @Test
    void neverBelowTheWeapon() {
        assertEquals(6, ModeledHitListener.damage(0.5, 0.5, 6, 0.12, 1), 1e-9);
    }

    /** El crítico de RPGRoll llega ya puesto: multiplica el golpe entero, no se toma por encantamiento. */
    @Test
    void aCriticalStaysACritical() {
        double base = vanilla(7, 3, 0.08);
        assertEquals(15, ModeledHitListener.damage(base, base * 1.5, 7, 0.08, 1), 1e-9);
    }

}
