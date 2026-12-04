package com.sack.rpgroll.combat.engine;

/** Cuánto lleva agachado un jugador preparando el ataque pesado, y con qué arma. */
final class Charge {

    private String weapon;
    private long since;
    private int full;

    void start(String weaponId, long tick, int fullTicks) {
        weapon = weaponId;
        since = tick;
        full = fullTicks;
    }

    void stop() {
        weapon = null;
    }

    long ticks(String weaponId, long tick) {
        return weaponId.equals(weapon) ? tick - since : 0;
    }

    /** Si en este tick llega a la carga completa. */
    boolean completes(long tick) {
        return weapon != null && tick - since == full;
    }
}
