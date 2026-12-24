package com.sack.rpgroll.combat.engine;

import com.sack.rpgroll.combat.model.AttackDef;

/**
 * El ataque en curso de un jugador: {@code IDLE → WINDUP → ACTIVE → RECOVERY → IDLE}. No sabe de Bukkit: se le
 * dicen los clics y los ticks, y contesta cuándo golpear.
 */
public final class Fighter {

    public enum Phase { IDLE, WINDUP, ACTIVE, RECOVERY }

    /** Qué hacer con un clic. */
    public enum Press { START, BUFFERED, IGNORED }

    /** Qué pasa en este tick. {@code CHAIN}: acabó y había un clic guardado. */
    public enum Signal { NONE, STRIKE, FINISHED, CHAIN }

    /**
     * @param inputGap ticks entre dos clics; un solo clic llega como ataque y como movimiento de brazo
     * @param buffer   ticks finales de un ataque en los que el clic se guarda para el siguiente
     */
    public record Timing(int inputGap, int buffer) {
    }

    private static final long NEVER = Long.MIN_VALUE / 2;

    private final Timing timing;

    private Phase phase = Phase.IDLE;
    private AttackDef attack;
    private String weapon;
    private long nextStrike;
    private int strikesLeft;
    private long end;
    private boolean buffered;
    private boolean locked;
    private long interruptibleFrom = NEVER;

    private long lastPress = NEVER;
    private int combo;
    private int comboWindow;
    private long comboUntil = NEVER;
    private String comboWeapon;

    public Fighter(Timing timing) {
        this.timing = timing;
    }

    /** Un clic. Con {@code START}, quien llama elige el ataque y llama a {@link #begin}. */
    public Press press(long tick) {

        if (tick - lastPress < timing.inputGap()) {
            return Press.IGNORED;
        }
        if (phase == Phase.IDLE) {
            lastPress = tick;
            return Press.START;
        }
        if (locked || buffered || phase == Phase.WINDUP || phase == Phase.ACTIVE && strikesLeft > 0
                || end - tick > timing.buffer()) {
            return Press.IGNORED;
        }
        lastPress = tick;
        buffered = true;
        return Press.BUFFERED;
    }

    /** @param light si avanza el combo; los demás ataques lo devuelven al principio */
    public void begin(AttackDef attack, String weapon, boolean light, int comboLength, int comboWindow, long tick) {

        int index = nextCombo(weapon, comboLength, tick);

        this.attack = attack;
        this.weapon = weapon;
        this.comboWindow = comboWindow;
        phase = Phase.WINDUP;
        buffered = false;
        locked = false;
        strikesLeft = attack.hits();
        nextStrike = tick + attack.windup();
        end = nextStrike + (long) (attack.hits() - 1) * attack.hitInterval() + attack.recovery();

        combo = light ? (index + 1) % comboLength : 0;
        comboWeapon = weapon;
        comboUntil = NEVER;
    }

    /** El golpe del combo que toca si el siguiente ataque empieza en {@code tick}. */
    public int nextCombo(String weapon, int length, long tick) {
        return weapon.equals(comboWeapon) && tick <= comboUntil ? combo % length : 0;
    }

    public Signal tick(long tick) {

        if (phase == Phase.IDLE) {
            return Signal.NONE;
        }
        if (strikesLeft > 0 && tick >= nextStrike) {
            strikesLeft--;
            nextStrike += attack.hitInterval();
            phase = strikesLeft > 0 ? Phase.ACTIVE : Phase.RECOVERY;
            return Signal.STRIKE;
        }
        if (strikesLeft == 0 && tick >= end) {
            phase = Phase.IDLE;
            comboUntil = locked ? NEVER : tick + comboWindow;
            boolean chain = buffered;
            buffered = false;
            locked = false;
            return chain ? Signal.CHAIN : Signal.FINISHED;
        }
        return Signal.NONE;
    }

    /**
     * Le pegaron: si aún preparaba el golpe, lo pierde y queda {@code lockTicks} sin poder atacar. En
     * {@code immunityTicks} no se le corta otro: si no, un arma rápida dejaría a una lenta sin atacar nunca.
     *
     * @return si cortó el ataque
     */
    public boolean interrupt(int lockTicks, int immunityTicks, long tick) {

        if (phase != Phase.WINDUP || attack.unstoppable() || tick < interruptibleFrom) {
            return false;
        }
        interruptibleFrom = tick + immunityTicks;
        phase = Phase.RECOVERY;
        strikesLeft = 0;
        end = tick + lockTicks;
        buffered = false;
        locked = true;
        combo = 0;
        return true;
    }

    /**
     * Chocó con un parry: pierde lo que le quedara del ataque, en la fase que sea, y queda {@code lockTicks} sin
     * poder atacar. También si no estaba atacando.
     */
    public void stagger(int lockTicks, long tick) {
        phase = Phase.RECOVERY;
        strikesLeft = 0;
        end = tick + lockTicks;
        buffered = false;
        locked = true;
        combo = 0;
    }

    /** En la recuperación de un ataque y sin castigo: lo que una esquiva puede cortar. */
    public boolean inRecovery() {
        return phase == Phase.RECOVERY && !locked;
    }

    /** Deja de atacar sin castigo: cambio de arma, muerte, teletransporte. */
    public void cancel() {
        phase = Phase.IDLE;
        strikesLeft = 0;
        buffered = false;
        locked = false;
        combo = 0;
        comboUntil = NEVER;
    }

    public boolean idle() {
        return phase == Phase.IDLE;
    }

    public Phase phase() {
        return phase;
    }

    public AttackDef attack() {
        return attack;
    }

    public String weapon() {
        return weapon;
    }
}
