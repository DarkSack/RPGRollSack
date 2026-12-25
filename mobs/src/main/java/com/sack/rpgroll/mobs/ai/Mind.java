package com.sack.rpgroll.mobs.ai;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Lo que recuerda una criatura entre decisión y decisión. */
public final class Mind {

    /** El daño recibido pesa la mitad pasado este tiempo. */
    static final long THREAT_HALF_LIFE = 15_000;
    /** De cuánto atrás sale el rumbo de alguien. */
    private static final long TRAIL = 1500;
    /** Bloques por segundo. Más despacio no va a ningún sitio; más rápido es un teletransporte, un élitro o un empujón. */
    private static final double SLOWEST = 1;
    private static final double FASTEST = 12;

    public enum Mode {
        IDLE, FIGHT, INTERCEPT, SURROUND, CIRCLE, FLANK, RETREAT, PROTECT, SEARCH, RETURN, FLEE, COVER, AVOID, OFF
    }

    /** Dónde y cuándo se supo de alguien por última vez, y si lo vio (y no solo lo oyó o le avisaron). */
    record Sighting(Vec at, long when, boolean seen) {
    }

    private record Threat(double amount, long when) {
    }

    private record Step(Vec at, long when) {
    }

    /** Hacia dónde y a cuántos bloques por segundo. */
    record Heading(double degrees, double speed) {
    }

    final Map<UUID, Sighting> known = new HashMap<>();
    /** Desde cuándo ve a cada uno sin haber reaccionado todavía. */
    final Map<UUID, Long> glimpsed = new HashMap<>();
    private final Map<UUID, Threat> threats = new HashMap<>();
    private final Map<UUID, Long> ignored = new HashMap<>();
    /** Por dónde ha pasado cada uno, que ella sepa. */
    private final Map<UUID, Deque<Step>> trails = new HashMap<>();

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
    /** Desde cuándo busca por dónde entrar, dónde estaba su objetivo, y el lado que eligió (grados desde él), si va a alguno. */
    long surroundSince;
    Vec surroundAt;
    Double surroundSide;
    /** Hasta entonces no intenta cortarle el paso: se atascó. */
    long straightUntil;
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
    /** Cuántos sitios ha mirado ya siguiendo el rastro. */
    int searchStep;
    /** Su puesto entre las que buscan o atacan al mismo: cada una va por un lado. */
    int place;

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

    /** Lo está viendo ahí. */
    void saw(UUID who, Vec at, long now) {
        Deque<Step> trail = trails.computeIfAbsent(who, id -> new ArrayDeque<>());
        if (!trail.isEmpty() && trail.getLast().when() >= now) {
            trail.removeLast();
        }
        if (!trail.isEmpty() && speed(trail.getLast(), new Step(at, now)) > FASTEST) {
            trail.clear();
        }
        trail.addLast(new Step(at, now));
        while (now - trail.getFirst().when() > TRAIL) {
            trail.removeFirst();
        }
    }

    /** Lo acaba de perder ahí: solo cuenta hacia dónde ha doblado, no por dónde venía. */
    void lost(UUID who, Vec at, long now) {
        Deque<Step> trail = trails.get(who);
        while (trail != null && trail.size() > 1) {
            trail.removeFirst();
        }
        saw(who, at, now);
    }

    /** Solo le interesan esos. */
    void trailsOf(Set<UUID> known) {
        trails.keySet().retainAll(known);
    }

    /** Hacia dónde iba la última vez que lo vio, o {@code null} si no iba a ningún sitio. */
    Heading heading(UUID who) {
        Deque<Step> trail = trails.get(who);
        if (trail == null || trail.size() < 2) {
            return null;
        }
        double speed = speed(trail.getFirst(), trail.getLast());
        return speed < SLOWEST ? null : new Heading(trail.getFirst().at().angleTo(trail.getLast().at()), speed);
    }

    private static double speed(Step from, Step to) {
        return from.at().flat(to.at()) * 1000 / (to.when() - from.when());
    }

    /** Acertó un golpe. */
    public void landed(long now) {
        landedAt = now;
    }

    void place(int place) {
        this.place = place;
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
        trails.remove(who);
        if (who.equals(target)) {
            target = null;
        }
    }

    void forgetAll() {
        known.clear();
        glimpsed.clear();
        trails.clear();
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
