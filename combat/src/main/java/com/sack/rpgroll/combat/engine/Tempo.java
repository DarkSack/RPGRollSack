package com.sack.rpgroll.combat.engine;

import com.sack.rpgroll.combat.model.AttackDef;

/**
 * El ritmo de un jugador sobre los ticks de sus ataques. Lo que un ritmo no llena de un tick se guarda para el siguiente:
 * con +5 % en un ataque de ocho ticks, uno de cada pocos dura siete.
 */
public final class Tempo {

    private double owed;

    /** @param speed 2 = la mitad de ticks */
    public AttackDef apply(AttackDef attack, double speed) {

        if (speed == 1) {
            return attack;
        }
        int windup = AttackDef.paced(attack.windup(), speed);
        int interval = AttackDef.paced(attack.hitInterval(), speed);
        int before = windup + (attack.hits() - 1) * interval;
        double exact = attack.ticks() / speed + owed;
        int recovery = (int) Math.max(1, Math.round(exact) - before);
        owed = Math.clamp(exact - before - recovery, -1, 1);
        return attack.timed(windup, interval, recovery);
    }

    /**
     * El ritmo que dan los porcentajes de un atributo de velocidad y {@code percent} más.
     *
     * @param value lo que vale el atributo con todo puesto
     * @param flat  lo que valdría sin porcentajes: su base y lo que suma el arma
     */
    public static double of(double value, double flat, double percent, double min, double max) {
        double own = flat <= 0 ? 1 : value / flat;
        return Math.clamp(own * (1 + percent / 100), min, max);
    }
}
