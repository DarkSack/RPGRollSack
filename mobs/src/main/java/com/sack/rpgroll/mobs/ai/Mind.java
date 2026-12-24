package com.sack.rpgroll.mobs.ai;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Lo que recuerda una criatura entre decisión y decisión. */
public final class Mind {

    /** El daño recibido pesa la mitad pasado este tiempo. */
    static final long THREAT_HALF_LIFE = 15_000;

    public enum Mode {
        IDLE, FIGHT, CIRCLE, FLANK, RETREAT, PROTECT, SEARCH, RETURN, FLEE, COVER, AVOID, OFF
    }

    /** Dónde y cuándo se supo de alguien por última vez, y si lo vio (y no solo lo oyó o le avisaron). */
    record Sighting(Vec at, long when, boolean seen) {
    }

    private record Threat(double amount, long when) {
    }

    final Map<UUID, Sighting> known = new HashMap<>();
    /** Desde cuándo ve a cada uno sin haber reaccionado todavía. */
    final Map<UUID, Long> glimpsed = new HashMap<>();
    private final Map<UUID, Threat> threats = new HashMap<>();
    private final Map<UUID, Long> ignored = new HashMap<>();

    final Vec home;
    UUID target;
    long targetSince;
    /** El último al que atacó, aunque ahora no lo vea. */
    UUID last;
    private Mode mode = Mode.IDLE;
    long modeSince;
    Squads.Turn turn = Squads.Turn.ALONE;
    long landedAt = Long.MIN_VALUE / 2;
    long flankSince;
    /** Un tirador: hasta entonces dispara, aunque se le acerquen. */
    long shootUntil;
    int side = 1;
    long sideSince;
    /** En {@link AiProfile.Style#ORBIT}: desde cuándo da vueltas y hasta cuándo dura la entrada. */
    long orbitSince;
    long pressUntil;
    long nextDodge;
    long fleeUntil;
    int fled;
    long blockedSince;
    long nextLeap;
    long coverUntil;
    boolean returning;
    Vec searchCenter;
    Vec searchPoint;
    long searchUntil;

    public Mind(Vec home) {
        this.home = home;
    }

    /** Alguien le hizo daño desde ahí, lo viera o no. */
    public void hurt(UUID by, Vec from, double amount, long now) {
        threats.put(by, new Threat(threat(by, now) + Math.max(0, amount), now));
        known.put(by, new Sighting(from, now, false));
    }

    /** Otra le avisa, o lo oyó. */
    public void heard(UUID who, Vec at, long now) {
        known.put(who, new Sighting(at, now, false));
    }

    /** Acertó un golpe. */
    public void landed(long now) {
        landedAt = now;
    }

    public void turn(Squads.Turn turn) {
        this.turn = turn;
    }

    /** No lo mira hasta entonces: otro plugin no deja atacarlo. */
    public void ignore(UUID who, long until) {
        ignored.put(who, until);
        forget(who);
    }

    boolean ignores(UUID who, long now) {
        Long until = ignored.get(who);
        if (until != null && now >= until) {
            ignored.remove(who);
            return false;
        }
        return until != null;
    }

    void forget(UUID who) {
        known.remove(who);
        glimpsed.remove(who);
        threats.remove(who);
        if (who.equals(target)) {
            target = null;
        }
    }

    void forgetAll() {
        known.clear();
        glimpsed.clear();
        target = null;
        searchPoint = null;
    }

    double threat(UUID who, long now) {
        Threat threat = threats.get(who);
        return threat == null ? 0 : threat.amount() * Math.pow(0.5, (now - threat.when()) / (double) THREAT_HALF_LIFE);
    }

    boolean hurtRecently(UUID who, long now, long within) {
        Threat threat = threats.get(who);
        return threat != null && now - threat.when() <= within;
    }

    void mode(Mode mode, long now) {
        if (this.mode != mode) {
            this.mode = mode;
            modeSince = now;
        }
    }

    public Mode mode() {
        return mode;
    }

    public UUID target() {
        return target;
    }

    /** Estaba buscando cómo llegar a su objetivo, o a cubierto porque no llega. */
    boolean doubts() {
        return blockedSince != 0 || mode == Mode.COVER;
    }

    /** A quién ataca, o atacaba si lo ha perdido de vista. */
    UUID quarry() {
        return target != null ? target : known.containsKey(last) ? last : null;
    }

    /** ¿Ha sabido de alguien al que atacar? */
    public boolean busy() {
        return target != null || !known.isEmpty();
    }

}
