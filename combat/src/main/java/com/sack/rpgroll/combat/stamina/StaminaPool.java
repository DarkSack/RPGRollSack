package com.sack.rpgroll.combat.stamina;

/** La stamina propia de un jugador. Se recupera sola: el valor se calcula al leerlo, sin tarea. */
final class StaminaPool {

    private final double max;
    private final double regenPerTick;
    private final int delay;
    private double base;
    private long since;

    StaminaPool(double max, double regenPerSecond, int delayTicks) {
        this.max = max;
        this.regenPerTick = regenPerSecond / 20;
        this.delay = delayTicks;
        this.base = max;
    }

    double value(long tick) {
        return Math.min(max, base + regenPerTick * Math.max(0, tick - since));
    }

    void spend(double amount, long tick) {
        base = Math.max(0, value(tick) - amount);
        since = tick + delay;
    }
}
