package com.sack.rpgroll.mobs.ai;

import com.sack.rpgroll.mobs.ai.AiProfile.Style;
import com.sack.rpgroll.mobs.ai.Decision.Act;
import com.sack.rpgroll.mobs.ai.Mind.Mode;
import com.sack.rpgroll.mobs.ai.Mind.Sighting;
import com.sack.rpgroll.mobs.ai.Situation.Ally;
import com.sack.rpgroll.mobs.ai.Situation.Candidate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.DoubleSupplier;

/**
 * Decide qué hace una criatura. No toca el servidor: de la situación a la decisión, y lo que recuerde en su {@link Mind}. Los
 * escenarios que cubre están numerados en el diseño (docs/superpowers/specs/2026-12-22-mobs-ia-design.md).
 */
public final class Brain {

    /** Al perderlo de vista, un momento más sabe por dónde va. */
    private static final long GRACE = 1000;
    private static final double MELEE = 2.5;
    /** Cono en el que alguien está mirando de frente (y su escudo cubre). */
    private static final double FRONT = 120;
    private static final double BLAST = 6;
    private static final long COVER_FOR = 8000;
    /** Antes de que el juego la mande a dar vueltas buscando otro camino. */
    private static final long LEAP_AFTER = 1000;
    private static final long LEAP_EVERY = 3000;
    /** Un tirador retrocede y dispara a ratos, sin mezclarlo. */
    private static final long BACK_FOR = 2500;
    private static final long SHOOT_FOR = 3000;
    /** Pegado a quien le apunta no salta: ya está encima. */
    private static final double DODGE_FROM = 4;
    /** Cuánto avanza en su círculo con cada decisión, y hasta dónde se le deja alejarse de él. */
    private static final double ORBIT_STEP = 35;
    private static final double ORBIT_SLACK = 4;
    /** Cortar el paso: desde qué velocidad y entre qué distancias, y cuánto se adelanta como mucho (segundos y bloques). */
    private static final double RUNS = 2.5;
    private static final double CUT_FROM = 4;
    private static final double CUT_TO = 16;
    private static final double CUT_SECONDS = 1.5;
    private static final double CUT_AHEAD = 5;
    /** Bloques por segundo a los que cuenta con llegar: cuanto más lejos está, más se adelanta. */
    private static final double CUT_PACE = 5;
    private static final long STRAIGHT_FOR = 2000;
    /** Entrar por el lado libre: entre qué distancias empieza, y a cuánto de su objetivo cuentan las demás. */
    private static final double SIDE_FROM = 3;
    private static final double SIDE_TO = 10;
    private static final double CROWD = 4;
    /** Cuánto abarca un lado hacia cada parte: hay cuatro. */
    private static final double SIDE = 45;
    /** A cuánto del centro de su lado ya entra a pegar, y cuánto gira de una vez para no pasarle por encima. */
    private static final double SIDE_REACHED = 20;
    private static final double SIDE_STEP = 65;
    /** Si no llegó a su lado, vuelve a intentarlo cuando a su objetivo lo han empujado así de lejos. */
    private static final double SIDE_MOVED = 4;
    private static final int[] SIDES = {90, -90, 180};
    private static final int[] FAN = {0, 45, -45, 90, -90};
    /** El rastro: a cuántos bloques del último sitio mira y cuánto se desvía del rumbo. */
    private static final int[][] TRAIL = {{6, 0}, {10, 35}, {10, -35}};

    private Brain() {
    }

    public static Decision decide(AiProfile profile, Mind mind, Situation now, long time, DoubleSupplier random) {

        if (!now.controllable()) {
            mind.mode(Mode.OFF, time);
            return Decision.NONE;
        }
        perceive(profile, mind, now, time);
        if (now.attacking()) {
            return mind.target == null ? Decision.NONE : Decision.on(Act.STAY, mind.target);
        }

        Decision home = returning(profile, mind, now, time);
        if (home != null) {
            return home;
        }
        Decision cover = covered(mind, now, time);
        if (cover != null) {
            return cover;
        }

        Candidate target = choose(profile, mind, now, time);
        if (target == null) {
            return search(profile, mind, now, time, random);
        }
        mind.searchPoint = null;

        Decision danger = blast(profile, mind, now, target, time);
        if (danger != null) {
            return danger;
        }
        Decision flight = flee(profile, mind, now, target, time);
        if (flight != null) {
            return flight;
        }
        Decision stuck = stuck(profile, mind, now, target, time);
        return stuck != null ? stuck : fight(profile, mind, now, target, time);
    }

    // ------------------------------------------------------------ Percibir

    private static void perceive(AiProfile profile, Mind mind, Situation now, long time) {

        AiProfile.Senses senses = profile.senses();
        long memory = Math.max(GRACE, senses.memoryMillis());
        mind.known.entrySet().removeIf(entry -> now.candidate(entry.getKey()) == null
                || !now.aware() && time - entry.getValue().when() > memory);
        mind.trailsOf(mind.known.keySet());
        mind.glimpsed.keySet().removeIf(id -> now.candidate(id) == null);
        if (mind.target != null && !mind.known.containsKey(mind.target)) {
            mind.target = null;
        }

        for (Candidate player : now.candidates()) {
            UUID id = player.id();
            if (mind.ignores(id, time)) {
                continue;
            }
            Sighting before = mind.known.get(id);
            if (now.aware() || sees(profile, mind, now, player, before != null, time)) {
                mind.known.put(id, new Sighting(player.at(), time, true));
                mind.saw(id, player.at(), time);
            } else if (before != null && before.seen() && time - before.when() < GRACE) {
                // Lo acaba de perder: sabe hacia dónde iba, pero la cuenta para olvidarlo sigue.
                mind.known.put(id, new Sighting(player.at(), before.when(), true));
                mind.lost(id, player.at(), time);
            } else if (now.ownSenses() && player.loud() && now.self().distance(player.at()) <= senses.hearing()) {
                mind.known.put(id, new Sighting(player.at(), time, false));
            }
        }
    }

    private static boolean sees(AiProfile profile, Mind mind, Situation now, Candidate player, boolean known, long time) {

        double distance = now.self().distance(player.at());
        boolean angry = mind.threat(player.id(), time) > 0.01;
        if (!now.ownSenses() && player.id().equals(now.vanillaTarget())) {
            return player.visible();
        }
        if (!player.visible() || distance > now.sight() * (angry || known ? 2 : 1)) {
            mind.glimpsed.remove(player.id());
            return false;
        }
        if (angry || known) {
            return true;
        }
        if (!now.ownSenses() || distance > 3 && !now.self().faces(now.yaw(), player.at(), profile.senses().fov())) {
            mind.glimpsed.remove(player.id());
            return false;
        }
        return time - mind.glimpsed.computeIfAbsent(player.id(), id -> time) >= profile.senses().noticeMillis();
    }

    /** El de más puntos entre los que ve; el que ya tiene, con ventaja. */
    private static Candidate choose(AiProfile profile, Mind mind, Situation now, long time) {

        double total = now.candidates().stream().mapToDouble(player -> mind.threat(player.id(), time)).sum();
        Candidate best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (Candidate player : now.candidates()) {
            Sighting sighting = mind.known.get(player.id());
            if (sighting == null || !sighting.seen() || time - sighting.when() >= GRACE) {
                continue;
            }
            double score = profile.target().distance() * (1 - now.self().distance(player.at()) / Math.max(1, now.sight()))
                    + profile.target().damage() * (total <= 0 ? 0 : mind.threat(player.id(), time) / total)
                    + profile.target().weak() * (1 - player.health())
                    + (player.eating() ? profile.target().healing() : 0);
            if (player.id().equals(mind.target)) {
                score += time - mind.targetSince < profile.target().stickMillis() ? 1000 : 0.25;
            }
            if (score > bestScore) {
                bestScore = score;
                best = player;
            }
        }
        UUID id = best == null ? null : best.id();
        if (id != null && !id.equals(mind.target)) {
            mind.targetSince = time;
            mind.flankSince = 0;
            mind.orbitSince = 0;
            mind.straightUntil = 0;
            mind.surroundSince = 0;
            mind.surroundSide = null;
            if (!id.equals(mind.last)) {
                // Al mismo no: al pie de su torre lo pierde y lo vuelve a ver sin parar.
                mind.blockedSince = 0;
                mind.last = id;
            }
        }
        mind.target = id;
        return best;
    }

    // ------------------------------------------------------------ Sin nadie a la vista

    private static Decision search(AiProfile profile, Mind mind, Situation now, long time, DoubleSupplier random) {

        Map.Entry<UUID, Sighting> last = mind.known.entrySet().stream()
                .max(Comparator.comparingLong(entry -> entry.getValue().when())).orElse(null);
        if (last == null) {
            mind.searchPoint = null;
            if (profile.homeRadius() > 0 && now.self().flat(mind.home) > 3) {
                mind.returning = true;
                return goHome(profile, mind, time);
            }
            mind.mode(Mode.IDLE, time);
            return Decision.NONE;
        }

        Vec center = last.getValue().at();
        if (mind.searchPoint == null || mind.searchCenter.distance(center) > 1) {
            mind.searchCenter = center;
            mind.searchPoint = center;
            mind.searchStep = 0;
            mind.searchUntil = time + 1000;
        } else if (now.self().flat(mind.searchPoint) < 2 || !now.moving() && time > mind.searchUntil) {
            // Si después lo oyó en otro sitio, el rumbo de antes ya no vale.
            Vec trail = last.getValue().seen() ? trail(profile, mind, last.getKey(), center) : null;
            mind.searchPoint = trail != null ? trail
                    : center.polar(random.getAsDouble() * 360, 3 + random.getAsDouble() * 4);
            mind.searchUntil = time + 1000;
        }
        mind.mode(Mode.SEARCH, time);
        return Decision.look(mind.searchPoint, profile.move().speed());
    }

    /** El siguiente sitio en la dirección en la que huía, o {@code null} si no hay rastro que seguir. */
    private static Vec trail(AiProfile profile, Mind mind, UUID who, Vec center) {
        Mind.Heading heading = profile.senses().track() ? mind.heading(who) : null;
        if (heading == null || mind.place >= FAN.length || mind.searchStep >= TRAIL.length) {
            return null;
        }
        int[] step = TRAIL[mind.searchStep++];
        Vec point = center.polar(heading.degrees() + FAN[mind.place] + step[1], step[0]);
        return profile.homeRadius() > 0 && point.flat(mind.home) > profile.homeRadius() ? null : point;
    }

    private static Decision returning(AiProfile profile, Mind mind, Situation now, long time) {

        if (profile.homeRadius() <= 0 || now.aware()) {
            return null;
        }
        double away = now.self().flat(mind.home);
        if (!mind.returning && away <= profile.homeRadius()) {
            return null;
        }
        if (mind.returning && away <= 3) {
            mind.returning = false;
            mind.forgetAll();
            return null;
        }
        if (away <= profile.homeRadius()) {
            for (Candidate player : now.candidates()) {
                if (player.visible() && mind.hurtRecently(player.id(), time, 3000)
                        && player.at().flat(mind.home) <= profile.homeRadius()) {
                    mind.returning = false;
                    return null;
                }
            }
        }
        mind.returning = true;
        mind.forgetAll();
        return goHome(profile, mind, time);
    }

    private static Decision goHome(AiProfile profile, Mind mind, long time) {
        mind.mode(Mode.RETURN, time);
        return Decision.move(null, List.of(mind.home), profile.move().speed());
    }

    // ------------------------------------------------------------ Apartarse

    private static Decision blast(AiProfile profile, Mind mind, Situation now, Candidate target, long time) {

        if (!profile.avoidBlasts() || now.arena()) {
            return null;
        }
        Vec nearest = now.blasts().stream().filter(blast -> blast.distance(now.self()) < BLAST)
                .min(Comparator.comparingDouble(now.self()::distance)).orElse(null);
        if (nearest == null) {
            return null;
        }
        mind.mode(Mode.AVOID, time);
        return Decision.move(target.id(), away(now.self(), nearest, 6), profile.move().retreatSpeed());
    }

    private static Decision flee(AiProfile profile, Mind mind, Situation now, Candidate target, long time) {

        AiProfile.Flee flee = profile.flee();
        if (now.arena() || flee.health() <= 0) {
            return null;
        }
        if (time >= mind.fleeUntil) {
            if (now.health() > flee.health() || mind.fled >= flee.times()) {
                return null;
            }
            mind.fled++;
            mind.fleeUntil = time + flee.forMillis();
        }
        double distance = now.self().distance(target.at());
        if (mind.mode() == Mode.FLEE && !now.moving() && distance < 3 && time - mind.modeSince >= 1000) {
            mind.fleeUntil = time;
            return null;
        }
        List<Vec> goals = new ArrayList<>();
        double from = now.self().angleTo(target.at());
        now.allies().stream().filter(ally -> ally.at().flat(now.self()) > 4 && ally.at().flat(now.self()) < 24
                        && Math.abs(Vec.turn(from, now.self().angleTo(ally.at()))) > 70)
                .min(Comparator.comparingDouble(ally -> ally.at().flat(now.self()))).ifPresent(ally -> goals.add(ally.at()));
        goals.addAll(away(now.self(), target.at(), 10));
        mind.mode(Mode.FLEE, time);
        return Decision.move(null, goals, profile.move().retreatSpeed());
    }

    /** A cubierto de quien le pega desde donde no llega: sigue ahí hasta que se pueda llegar a él o se canse. */
    private static Decision covered(Mind mind, Situation now, long time) {

        if (time >= mind.coverUntil || now.arena()) {
            return null;
        }
        Candidate target = mind.target == null ? null : now.candidate(mind.target);
        if (target == null || !now.blocked()) {
            mind.coverUntil = 0;
            mind.blockedSince = 0;
            return null;
        }
        mind.known.put(target.id(), new Sighting(target.at(), time, true));
        return Decision.on(Act.COVER, target.id());
    }

    /** ¿Le da un golpe desde ahí? Dos bloques más arriba, no. */
    static boolean reaches(Vec self, Vec target) {
        return self.flat(target) <= MELEE && Math.abs(self.y() - target.y()) < 1.5;
    }

    private static Decision stuck(AiProfile profile, Mind mind, Situation now, Candidate target, long time) {

        double flat = now.self().flat(target.at());
        if (!now.blocked() || now.ranged() || reaches(now.self(), target.at())) {
            mind.blockedSince = 0;
            return null;
        }
        if (mind.blockedSince == 0) {
            mind.blockedSince = time;
        }
        double up = target.at().y() - now.self().y();
        if (up > 0.5 && up <= profile.stuck().leap() && flat <= 4.5 && time >= mind.nextLeap
                && time - mind.blockedSince >= LEAP_AFTER) {
            mind.nextLeap = time + LEAP_EVERY;
            mind.mode(Mode.FIGHT, time);
            return Decision.on(Act.LEAP, target.id());
        }
        // Si además le está pegando desde ahí, no espera.
        long wait = mind.hurtRecently(target.id(), time, 2000) ? Math.min(LEAP_AFTER, profile.stuck().afterMillis())
                : profile.stuck().afterMillis();
        if (time - mind.blockedSince < wait || !profile.stuck().cover() || now.arena()) {
            return null;
        }
        mind.coverUntil = time + COVER_FOR;
        // Al salir vuelve a intentarlo antes de esconderse otra vez.
        mind.blockedSince = 0;
        mind.mode(Mode.COVER, time);
        return Decision.on(Act.COVER, target.id());
    }

    // ------------------------------------------------------------ Pelear

    private static Decision fight(AiProfile profile, Mind mind, Situation now, Candidate target, long time) {

        Vec self = now.self();
        AiProfile.Move move = profile.move();
        double distance = self.distance(target.at());
        boolean watched = target.at().faces(target.yaw(), self, FRONT);

        if (move.dodgeMillis() > 0 && target.aiming() && watched && distance > DODGE_FROM && time >= mind.nextDodge) {
            mind.nextDodge = time + move.dodgeMillis();
            mind.side = -mind.side;
            mind.mode(Mode.AVOID, time);
            double across = self.angleTo(target.at()) + 90;
            return Decision.dodge(target.id(), List.of(self.polar(across, 2.5 * mind.side), self.polar(across, -2.5 * mind.side)));
        }

        if (profile.style() == Style.KEEP) {
            boolean backing = mind.mode() == Mode.RETREAT;
            long since = time - mind.modeSince;
            if (backing && (distance >= move.min() + 3 || since >= BACK_FOR || !now.moving() && since >= 1000)) {
                // Ya está lejos, o contra la pared: tensar el arco lleva su tiempo.
                backing = false;
                mind.shootUntil = time + SHOOT_FOR;
            }
            return backing || distance < move.min() && time >= mind.shootUntil
                    ? retreat(mind, self, target, move, 4, time) : attack(mind, target, time);
        }

        boolean open = target.eating();
        if (profile.group().protect() && distance > 4) {
            Ally wounded = now.allies().stream().filter(ally -> ally.ranged() && ally.health() < 0.5
                            && target.id().equals(ally.target()) && ally.at().flat(self) <= 14
                            && ally.at().flat(target.at()) <= 10)
                    .min(Comparator.comparingDouble(Ally::health)).orElse(null);
            if (wounded != null) {
                mind.mode(Mode.PROTECT, time);
                return Decision.move(target.id(), List.of(wounded.at().polar(wounded.at().angleTo(target.at()), 2)),
                        move.speed());
            }
        }
        if (profile.style() == Style.FLANK && time - mind.landedAt < move.restMillis()) {
            mind.flankSince = 0;
            return retreat(mind, self, target, move, 5, time);
        }
        if (profile.style() == Style.ORBIT) {
            return open ? attack(mind, target, time) : orbit(mind, now, target, move, distance, time);
        }
        if (!open && !mind.turn.attacks() && distance < move.circle() + 8) {
            mind.mode(Mode.CIRCLE, time);
            // El círculo gira a pasos: nadie se queda plantado, y no hay que buscar ruta nueva a cada momento.
            double angle = mind.turn.angle() + time / 2000 * 30 % 360;
            Vec center = ahead(mind, target, 1, move.intercept());
            return Decision.move(target.id(), List.of(center.polar(angle, move.circle()),
                    center.polar(angle + 40, move.circle())), move.speed());
        }
        Decision cut = open ? null : cut(mind, now, target, move, distance, time);
        if (cut != null) {
            return cut;
        }
        Decision side = open || !profile.group().surround() ? null : side(mind, now, target, profile, distance, time);
        if (side != null) {
            return side;
        }
        if (!open && watched && flanks(profile, target, distance)) {
            if (mind.flankSince == 0) {
                mind.flankSince = time;
            }
            if (time - mind.flankSince < move.patienceMillis()) {
                mind.mode(Mode.FLANK, time);
                return Decision.move(target.id(), around(self, target.at()), move.speed());
            }
        } else if (!watched) {
            mind.flankSince = 0;
        }
        if (move.zigzag() && target.aiming() && watched && distance > 6) {
            if (time - mind.sideSince >= 800) {
                mind.side = -mind.side;
                mind.sideSince = time;
            }
            mind.mode(Mode.FIGHT, time);
            Vec ahead = self.polar(self.angleTo(target.at()), 3.5);
            double across = self.angleTo(target.at()) + 90;
            return Decision.move(target.id(), List.of(ahead.polar(across, 2.5 * mind.side), ahead), move.speed());
        }
        return attack(mind, target, time);
    }

    /** A donde va a estar quien huye de lado, o {@code null} si no gana nada con eso. */
    private static Decision cut(Mind mind, Situation now, Candidate target, AiProfile.Move move, double distance,
            long time) {

        Mind.Heading heading = mind.heading(target.id());
        if (move.intercept() <= 0 || heading == null || heading.speed() < RUNS || distance < CUT_FROM
                || distance > CUT_TO || now.blocked() || time < mind.straightUntil) {
            return null;
        }
        double across = Math.abs(Vec.turn(now.self().angleTo(target.at()), heading.degrees()));
        if (across < 30 || across > 150) {
            return null;
        }
        if (mind.mode() == Mode.INTERCEPT && !now.moving() && time - mind.modeSince >= 1000) {
            mind.straightUntil = time + STRAIGHT_FOR;
            return null;
        }
        mind.mode(Mode.INTERCEPT, time);
        return Decision.move(target.id(), List.of(ahead(mind, target, Math.min(CUT_SECONDS, distance / CUT_PACE),
                move.intercept())), move.speed());
    }

    /** Dónde estará dentro de {@code seconds} si sigue corriendo igual; si no corre, donde está. */
    private static Vec ahead(Mind mind, Candidate target, double seconds, double share) {
        Mind.Heading heading = mind.heading(target.id());
        return heading == null || heading.speed() < RUNS ? target.at()
                : target.at().polar(heading.degrees(), Math.min(CUT_AHEAD, heading.speed() * seconds * share));
    }

    /** Hacia el lado con menos compañeras, o {@code null} si el suyo está libre o ya lo ha intentado bastante. */
    private static Decision side(Mind mind, Situation now, Candidate target, AiProfile profile, double distance,
            long time) {

        AiProfile.Move move = profile.move();
        if (distance > SIDE_TO) {
            mind.surroundSince = 0;
            mind.surroundSide = null;
            return null;
        }
        if (mind.surroundSince != 0 && time - mind.surroundSince >= move.patienceMillis()
                && mind.surroundAt.flat(target.at()) >= SIDE_MOVED && !runs(mind, target)) {
            mind.surroundSince = 0;
            mind.surroundSide = null;
        }
        if (mind.surroundSide == null && distance < SIDE_FROM || now.blocked()
                || mind.surroundSince != 0 && time - mind.surroundSince >= move.patienceMillis()) {
            return null;
        }
        double from = target.at().angleTo(now.self());
        if (mind.surroundSide == null) {
            long mine = crowd(now, target, from);
            if (mine < 2) {
                return null;
            }
            // Deciden casi a la vez: entre lados iguales, cada una empieza por uno.
            for (int i = 0; i < SIDES.length; i++) {
                double side = from + SIDES[(mind.place + i) % SIDES.length];
                long there = crowd(now, target, side);
                if (there < mine) {
                    mine = there;
                    mind.surroundSide = side;
                }
            }
            if (mind.surroundSide == null) {
                return null;
            }
            if (mind.surroundSince == 0) {
                mind.surroundSince = time;
                mind.surroundAt = target.at();
            }
        }
        double left = Vec.turn(from, mind.surroundSide);
        if (Math.abs(left) <= SIDE_REACHED) {
            mind.surroundSince = 0;
            mind.surroundSide = null;
            return null;
        }
        mind.mode(Mode.SURROUND, time);
        double step = Math.clamp(left, -SIDE_STEP, SIDE_STEP);
        return Decision.move(target.id(), List.of(target.at().polar(from + step, CROWD)),
                move.speed() * profile.group().surroundSpeed());
    }

    private static boolean runs(Mind mind, Candidate target) {
        Mind.Heading heading = mind.heading(target.id());
        return heading != null && heading.speed() >= RUNS;
    }

    /** Cuántas le están pegando ya por ese lado. */
    private static long crowd(Situation now, Candidate target, double side) {
        return now.allies().stream().filter(ally -> target.id().equals(ally.target())
                && ally.at().flat(target.at()) <= CROWD
                && Math.abs(Vec.turn(side, target.at().angleTo(ally.at()))) <= SIDE).count();
    }

    /** Alrededor, siempre hacia el mismo lado mientras pueda, y cada {@code patience} entra a pegar. */
    private static Decision orbit(Mind mind, Situation now, Candidate target, AiProfile.Move move, double distance,
            long time) {

        if (time < mind.pressUntil) {
            return attack(mind, target, time);
        }
        if (distance > move.circle() + ORBIT_SLACK) {
            mind.orbitSince = 0;
            return attack(mind, target, time);
        }
        if (mind.orbitSince == 0) {
            mind.orbitSince = time;
        }
        if (time - mind.orbitSince >= move.patienceMillis()) {
            mind.orbitSince = 0;
            mind.pressUntil = time + move.restMillis();
            return attack(mind, target, time);
        }
        if (!now.moving() && time - mind.sideSince >= 1000) {
            mind.side = -mind.side;
            mind.sideSince = time;
        }
        mind.mode(Mode.CIRCLE, time);
        double from = target.at().angleTo(now.self());
        return Decision.move(target.id(), List.of(target.at().polar(from + ORBIT_STEP * mind.side, move.circle()),
                target.at().polar(from - ORBIT_STEP * mind.side, move.circle())), move.speed());
    }

    private static boolean flanks(AiProfile profile, Candidate target, double distance) {
        return switch (profile.style()) {
            case FLANK -> distance < 12;
            case STALK -> distance > 5 && distance < 16;
            default -> profile.move().flankShield() && target.blocking() && distance < 7;
        };
    }

    private static Decision attack(Mind mind, Candidate target, long time) {
        mind.mode(Mode.FIGHT, time);
        return Decision.on(Act.ATTACK, target.id());
    }

    private static Decision retreat(Mind mind, Vec self, Candidate target, AiProfile.Move move, double steps, long time) {
        mind.mode(Mode.RETREAT, time);
        return Decision.move(target.id(), away(self, target.at(), Math.max(4, steps)), move.retreatSpeed());
    }

    /** Rodearlo sin pasar por delante: un cuarto de vuelta por cada lado, sin arrimarse más de la cuenta. */
    private static List<Vec> around(Vec self, Vec target) {
        double radius = Math.max(3, target.flat(self) * 0.85);
        double from = target.angleTo(self);
        return List.of(target.polar(from + 65, radius), target.polar(from - 65, radius));
    }

    /** Lejos de {@code from}: recto, y si no se puede, abriéndose. */
    private static List<Vec> away(Vec self, Vec from, double steps) {
        double angle = from.flat(self) < 0.01 ? 0 : from.angleTo(self);
        List<Vec> goals = new ArrayList<>();
        for (int turn : FAN) {
            goals.add(self.polar(angle + turn, steps));
        }
        return goals;
    }

}
