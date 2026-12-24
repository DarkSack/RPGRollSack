package com.sack.rpgroll.combat.stamina;

/**
 * Lo que la pelea le ha quitado a la stamina de un jugador y aún no ha vuelto. Vuelve al dejar de gastar, y nunca más
 * de lo que quitó: atacar no sirve para recuperar lo que se fue corriendo o saltando.
 */
final class Refund {

    /** Lo que dura el combate de RPGRoll-Extras desde el último golpe. */
    private static final int FIGHT_TICKS = 200;

    private final double perTick;
    private final int delay;
    private final double drainPerTick;
    private double owed;
    private long restingFrom;
    private long fightUntil;

    /** @param drainPerTick lo que Extras quita por estar en combate */
    Refund(double perSecond, int delayTicks, double drainPerTick) {
        this.perTick = perSecond / 20;
        this.delay = delayTicks;
        this.drainPerTick = drainPerTick;
    }

    void spent(double amount, long tick) {
        owed += amount;
        restingFrom = tick + delay;
        fightUntil = tick + FIGHT_TICKS;
    }

    /** Lo que toca devolver de los últimos {@code ticks}. */
    double due(int ticks, long tick) {
        if (tick <= fightUntil) {
            owed += drainPerTick * ticks;
        }
        if (tick < restingFrom) {
            return 0;
        }
        double back = Math.min(owed, perTick * ticks);
        owed -= back;
        return back;
    }

    /** Ya está lleno: no se le debe nada. */
    void forgive() {
        owed = 0;
    }

    boolean over(long tick) {
        return owed <= 0 && tick > fightUntil;
    }
}
