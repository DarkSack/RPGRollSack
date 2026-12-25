package com.sack.rpgroll.mobs.ai;

import com.sack.rpgroll.mobs.ai.Decision.Act;
import com.sack.rpgroll.mobs.ai.Mind.Mode;
import com.sack.rpgroll.mobs.ai.Situation.Ally;
import com.sack.rpgroll.mobs.ai.Situation.Candidate;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Los escenarios del diseño que se deciden sin servidor; el número es el de su tabla. La criatura está en (0, 64, 0) y mira al sur. */
class BrainTest {

    private static final UUID ANA = new UUID(0, 1);
    private static final UUID LUIS = new UUID(0, 2);

    private final List<Candidate> players = new ArrayList<>();
    private final List<Ally> allies = new ArrayList<>();
    private final List<Vec> blasts = new ArrayList<>();
    private Mind mind = new Mind(new Vec(0, 64, 0));
    private Vec self = new Vec(0, 64, 0);
    private double health = 1;
    private boolean ownSenses = true;
    private boolean ranged;
    private boolean arena;
    private boolean hunting;
    private boolean attacking;
    private boolean controllable = true;
    private boolean moving = true;
    private boolean blocked;
    private UUID vanilla;
    private long now = 100_000;

    // ------------------------------------------------------------ 1-6: ver, oír, buscar

    @Test
    void s01_notSeenIsNotAttacked() {
        players.add(player(ANA, 0, 10).visible(false).build());
        assertEquals(Act.NONE, after("brute", 2000).act());
        assertNull(mind.target());
    }

    @Test
    void s01_behindItsBackIsNotSeen() {
        players.add(player(ANA, 0, -10).build());
        assertEquals(Act.NONE, after("brute", 2000).act());
    }

    @Test
    void s01_seenTakesAMomentToNotice() {
        players.add(player(ANA, 0, 10).build());
        assertEquals(Act.NONE, decide("brute").act());
        assertEquals(ANA, after("brute", 1000).target());
    }

    @Test
    void s02_noiseIsInvestigated() {
        players.add(player(ANA, 0, -10).visible(false).loud(true).build());
        Decision decision = decide("brute");
        assertEquals(Mode.SEARCH, mind.mode());
        assertNull(decision.target());
        assertNear(new Vec(0, 64, -10), decision.goals().getFirst(), 0.1);
    }

    @Test
    void s03_sneakingIsNotHeard() {
        players.add(player(ANA, 0, -6).visible(false).loud(false).build());
        assertEquals(Act.NONE, after("brute", 2000).act());
    }

    @Test
    void s04_hidingMakesItSearchAndThenGiveUp() {
        fightWithAna(8, "brute");
        players.set(0, player(ANA, 20, 8).visible(false).build());
        now += 1500;
        Decision decision = decide("brute");
        assertEquals(Mode.SEARCH, mind.mode());
        assertNull(decision.target(), "sin objetivo: si no, la IA del juego lo sigue a través de la pared");
        assertNear(new Vec(0, 64, 8), decision.goals().getFirst(), 0.1);

        now += 60_000;
        assertEquals(Act.NONE, decide("brute").act());
        assertEquals(Mode.IDLE, mind.mode());
    }

    @Test
    void s04_looksAroundWhereItLostHim() {
        fightWithAna(8, "brute");
        players.set(0, player(ANA, 20, 8).visible(false).build());
        now += 1500;
        decide("brute");
        self = new Vec(0, 64, 7.5);
        now += 500;
        Vec next = decide("brute").goals().getFirst();
        assertTrue(next.flat(new Vec(0, 64, 8)) > 2, "otro sitio, no el mismo punto: " + next);
    }

    @Test
    void s05_seenAgainWhileSearching() {
        s04_hidingStarts();
        players.set(0, player(ANA, 2, 9).build());
        now += 500;
        assertEquals(ANA, decide("brute").target());
        assertEquals(Mode.FIGHT, mind.mode());
    }

    private void s04_hidingStarts() {
        fightWithAna(8, "brute");
        players.set(0, player(ANA, 20, 8).visible(false).build());
        now += 1500;
        decide("brute");
        assertEquals(Mode.SEARCH, mind.mode());
    }

    @Test
    void s06_shotFromOutOfSight() {
        players.add(player(ANA, 0, -40).visible(false).build());
        mind.hurt(ANA, new Vec(0, 64, -40), 5, now);
        Decision decision = decide("brute");
        assertEquals(Mode.SEARCH, mind.mode());
        assertNear(new Vec(0, 64, -40), decision.goals().getFirst(), 0.1);
    }

    // ------------------------------------------------------------ 7-9: a por quién

    @Test
    void s07_theOneWhoHurtsMostNotOnlyTheNearest() {
        players.add(player(ANA, 0, 6).build());
        players.add(player(LUIS, 1, 9).build());
        mind.hurt(LUIS, new Vec(1, 64, 9), 40, now);
        assertEquals(LUIS, after("brute", 1000).target());
    }

    @Test
    void s07_doesNotChangeEveryMoment() {
        fightWithAna(6, "brute");
        players.add(player(LUIS, 1, 5).build());
        for (int i = 0; i < 4; i++) {
            now += 500;
            assertEquals(ANA, decide("brute").target());
        }
    }

    @Test
    void s07_oldDamageIsForgotten() {
        mind.hurt(ANA, self, 40, now);
        assertEquals(40, mind.threat(ANA, now), 0.01);
        assertEquals(20, mind.threat(ANA, now + Mind.THREAT_HALF_LIFE), 0.01);
    }

    @Test
    void s08_goneMeansTheNextOne() {
        fightWithAna(6, "brute");
        players.clear();
        players.add(player(LUIS, 1, 8).build());
        decide("brute");
        assertEquals(LUIS, after("brute", 1000).target());
    }

    @Test
    void s08_goneAndNobodyElse() {
        fightWithAna(6, "brute");
        players.clear();
        assertEquals(Act.NONE, decide("brute").act());
        assertNull(mind.target());
    }

    // ------------------------------------------------------------ Sentidos del juego: variantes y vanilla

    @Test
    void s01_vanillaSensesDecideForVariants() {
        ownSenses = false;
        players.add(player(ANA, 0, 4).loud(true).build());
        assertEquals(Act.NONE, after("brute", 3000).act(), "una araña de día o un enderman no atacan porque sí");
        vanilla = ANA;
        assertEquals(ANA, decide("brute").target());
    }

    @Test
    void s12_alertedOnesGoToLookEvenWithVanillaSenses() {
        ownSenses = false;
        players.add(player(ANA, 0, 12).visible(false).build());
        mind.heard(ANA, new Vec(0, 64, 12), now);
        decide("brute");
        assertEquals(Mode.SEARCH, mind.mode());
    }

    // ------------------------------------------------------------ 13-17: cómo pelea

    @Test
    void s13_withoutATurnItCircles() {
        fightWithAna(6, "pack");
        mind.turn(new Squads.Turn(false, 90));
        now += 500;
        Decision decision = decide("pack");
        assertEquals(Mode.CIRCLE, mind.mode());
        assertEquals(4.5, decision.goals().getFirst().flat(new Vec(0, 64, 6)), 0.01);
        assertEquals(ANA, decision.target(), "sigue pendiente de ella");
    }

    @Test
    void s13_withATurnItAttacks() {
        fightWithAna(6, "pack");
        mind.turn(new Squads.Turn(true, 0));
        assertEquals(Act.ATTACK, decide("pack").act());
    }

    @Test
    void s15_shieldIsFlanked() {
        fightWithAna(4, "brute");
        players.set(0, player(ANA, 0, 4).yaw(180).blocking(true).build());
        Decision decision = decide("brute");
        assertEquals(Mode.FLANK, mind.mode());
        assertEquals(2, decision.goals().size(), "por un lado y, si no se puede, por el otro");
        for (Vec goal : decision.goals()) {
            assertTrue(Math.abs(goal.x()) > 1.5, "hacia un lado: " + goal);
        }
    }

    @Test
    void s15_fromBehindTheShieldDoesNotMatter() {
        fightWithAna(4, "brute");
        players.set(0, player(ANA, 0, 4).yaw(0).blocking(true).build());
        assertEquals(Act.ATTACK, decide("brute").act());
    }

    @Test
    void s16_zigzagWhenAimedAt() {
        fightWithAna(14, "brute");
        players.set(0, player(ANA, 0, 14).yaw(180).aiming(true).build());
        Vec first = decide("brute").goals().getFirst();
        now += 1000;
        Vec second = decide("brute").goals().getFirst();
        assertTrue(first.x() * second.x() < 0, "un lado y luego el otro: " + first + " " + second);
        assertTrue(first.z() > 2, "y acercándose: " + first);
    }

    @Test
    void s17_eatingInvitesEvenWithoutATurn() {
        fightWithAna(6, "pack");
        mind.turn(new Squads.Turn(false, 90));
        players.set(0, player(ANA, 0, 6).eating(true).build());
        assertEquals(Act.ATTACK, decide("pack").act());
    }

    @Test
    void archerBacksOffWhenTooCloseAndShootsOtherwise() {
        ranged = true;
        fightWithAna(10, "archer");
        assertEquals(Act.ATTACK, decide("archer").act(), "a distancia manda su arco");
        players.set(0, player(ANA, 0, 3).build());
        Decision decision = decide("archer");
        assertEquals(Mode.RETREAT, mind.mode());
        assertTrue(decision.goals().getFirst().z() < -2, "hacia atrás: " + decision.goals().getFirst());
    }

    @Test
    void archerHasTimeToDrawItsBow() {
        ranged = true;
        fightWithAna(10, "archer");
        int changes = 0;
        for (int i = 0; i < 24; i++) {
            Mode before = mind.mode();
            // Ana lo persigue: entre 4 y 5 bloques, justo en el límite.
            players.set(0, player(ANA, 0, i % 2 == 0 ? 4.2 : 5).build());
            now += 500;
            decide("archer");
            changes += before == mind.mode() ? 0 : 1;
        }
        assertTrue(changes <= 6, "en 12 s cambia " + changes + " veces");
    }

    @Test
    void archerWithItsBackToTheWallShoots() {
        ranged = true;
        fightWithAna(3, "archer");
        moving = false;
        now += 500;
        decide("archer");
        now += 2000;
        assertEquals(Act.ATTACK, decide("archer").act());
    }

    @Test
    void assassinGoesAroundThenHitsThenLeaves() {
        fightWithAna(6, "assassin");
        players.set(0, player(ANA, 0, 6).yaw(180).build());
        decide("assassin");
        assertEquals(Mode.FLANK, mind.mode());

        players.set(0, player(ANA, 0, 6).yaw(0).build());
        assertEquals(Act.ATTACK, decide("assassin").act(), "de espaldas, ataca");

        mind.landed(now);
        now += 300;
        decide("assassin");
        assertEquals(Mode.RETREAT, mind.mode());
    }

    @Test
    void assassinDoesNotCircleForever() {
        fightWithAna(6, "assassin");
        players.set(0, player(ANA, 0, 6).yaw(180).build());
        decide("assassin");
        now += 6000;
        assertEquals(Act.ATTACK, decide("assassin").act());
    }

    @Test
    void creeperStopsStalkingUpClose() {
        fightWithAna(9, "stalker");
        players.set(0, player(ANA, 0, 9).yaw(180).build());
        decide("stalker");
        assertEquals(Mode.FLANK, mind.mode());
        players.set(0, player(ANA, 0, 3).yaw(180).build());
        assertEquals(Act.ATTACK, decide("stalker").act(), "de cerca manda su mecha");
    }

    @Test
    void bruteStandsBeforeAWoundedArcher() {
        fightWithAna(12, "brute");
        allies.add(new Ally(LUIS, new Vec(6, 64, 4), true, 0.3, ANA));
        Decision decision = decide("brute");
        assertEquals(Mode.PROTECT, mind.mode());
        assertTrue(decision.goals().getFirst().flat(new Vec(6, 64, 4)) < 3);
    }

    // ------------------------------------------------------------ 18-22: cuando va mal

    @Test
    void s18_leapsIfItReaches() {
        fightWithAna(3, "brute");
        players.set(0, player(ANA, 0, 3).y(66.5).build());
        blocked = true;
        decide("brute");
        now += 5000;
        assertEquals(Act.LEAP, decide("brute").act());
        now += 500;
        assertNotEquals(Act.LEAP, decide("brute").act(), "no salta sin parar");
    }

    @Test
    void s18_leapsAlsoWhenItIsRightBelow() {
        fightWithAna(3, "brute");
        self = new Vec(0, 64, 2);
        players.set(0, player(ANA, 0, 3).y(66).build());
        blocked = true;
        decide("brute");
        now += 5000;
        assertEquals(Act.LEAP, decide("brute").act(), "a dos bloques de altura no llega con la mano");
    }

    @Test
    void s18_takesCoverFromATower() {
        fightWithAna(3, "brute");
        players.set(0, player(ANA, 0, 3).y(75).build());
        blocked = true;
        decide("brute");
        now += 5000;
        Decision decision = decide("brute");
        assertEquals(Act.COVER, decision.act());

        now += 1000;
        players.set(0, player(ANA, 0, 3).y(75).visible(false).build());
        assertEquals(Act.COVER, decide("brute").act(), "a cubierto no se pone a buscarla");

        blocked = false;
        players.set(0, player(ANA, 0, 5).build());
        now += 500;
        assertEquals(Act.ATTACK, decide("brute").act(), "si baja, sale");
    }

    @Test
    void s18_shotFromATowerItDoesNotWaitToTakeCover() {
        fightWithAna(8, "brute");
        players.set(0, player(ANA, 0, 8).y(75).build());
        blocked = true;
        decide("brute");
        mind.hurt(ANA, new Vec(0, 75, 8), 5, now);
        now += 1000;
        assertEquals(Act.COVER, decide("brute").act());
    }

    @Test
    void s18_loosingSightAtTheFootOfTheTowerStillCounts() {
        fightWithAna(3, "brute");
        blocked = true;
        boolean covered = false;
        for (int i = 0; i < 24 && !covered; i++) {
            // Pegada a la torre no la ve; al apartarse un poco, sí.
            players.set(0, player(ANA, 0, 3).y(71).visible(i % 4 < 2).build());
            now += 500;
            covered = decide("brute").act() == Act.COVER;
        }
        assertTrue(covered);
    }

    @Test
    void s18_archersKeepShooting() {
        ranged = true;
        fightWithAna(10, "archer");
        blocked = true;
        decide("archer");
        now += 5000;
        assertEquals(Act.ATTACK, decide("archer").act());
    }

    @Test
    void s21_fleesOnceTowardsItsOwn() {
        fightWithAna(5, "coward");
        allies.add(new Ally(LUIS, new Vec(-10, 64, -8), false, 1, null));
        health = 0.2;
        Decision decision = decide("coward");
        assertEquals(Mode.FLEE, mind.mode());
        assertNull(decision.target());
        assertTrue(decision.holdsTarget(), "que el juego no le devuelva el objetivo mientras huye");
        assertNear(new Vec(-10, 64, -8), decision.goals().getFirst(), 0.1);

        now += 7000;
        assertEquals(ANA, decide("coward").target(), "vuelve");
        now += 7000;
        decide("coward");
        assertNotEquals(Mode.FLEE, mind.mode(), "una sola vez");
    }

    @Test
    void s21_neverTowardsThePlayer() {
        fightWithAna(5, "coward");
        allies.add(new Ally(LUIS, new Vec(0, 64, 12), false, 1, null));
        health = 0.2;
        assertTrue(decide("coward").goals().getFirst().z() < 0);
    }

    @Test
    void s22_corneredFights() {
        fightWithAna(2, "coward");
        health = 0.2;
        decide("coward");
        moving = false;
        now += 1500;
        assertEquals(Act.ATTACK, decide("coward").act());
    }

    // ------------------------------------------------------------ 23-28

    @Test
    void s23_goesHomeWhenDrawnAway() {
        mind = new Mind(new Vec(0, 64, -40));
        players.add(player(ANA, 0, 5).build());
        Decision decision = after("guard", 1000);
        assertEquals(Mode.RETURN, mind.mode());
        assertNull(decision.target());
        assertTrue(decision.holdsTarget());
        assertNear(new Vec(0, 64, -40), decision.goals().getFirst(), 0.1);

        self = new Vec(0, 64, -30);
        now += 500;
        decide("guard");
        assertEquals(Mode.RETURN, mind.mode(), "ya está en su zona, pero no para hasta llegar");
    }

    @Test
    void s24_defendsItselfOnTheWayInsideItsArea() {
        s23_goesHomeWhenDrawnAway();
        players.set(0, player(ANA, 0, -26).build());
        mind.hurt(ANA, new Vec(0, 64, -26), 4, now);
        assertEquals(ANA, decide("guard").target());
    }

    @Test
    void s25_awayFromABlast() {
        fightWithAna(6, "brute");
        blasts.add(new Vec(0, 64, 2));
        Decision decision = decide("brute");
        assertEquals(Mode.AVOID, mind.mode());
        assertTrue(decision.goals().getFirst().z() < -2);
    }

    @Test
    void s26_notControllable() {
        players.add(player(ANA, 0, 5).build());
        controllable = false;
        assertEquals(Act.NONE, after("brute", 1000).act());
    }

    @Test
    void s27_whileWarningAnAttack() {
        fightWithAna(6, "brute");
        attacking = true;
        players.add(player(LUIS, 0, 2).build());
        mind.hurt(LUIS, self, 100, now);
        now += 10_000;
        Decision decision = decide("brute");
        assertEquals(Act.STAY, decision.act());
        assertEquals(ANA, decision.target());
    }

    @Test
    void s28_inAnArenaItNeitherFleesNorSearchesNorReturns() {
        arena = true;
        health = 0.05;
        mind = new Mind(new Vec(0, 64, -40));
        players.add(player(ANA, 0, -9).visible(false).build());
        for (String profile : List.of("coward", "guard", "boss")) {
            assertEquals(ANA, after(profile, 1000).target(), profile);
            assertTrue(mind.mode() == Mode.FIGHT || mind.mode() == Mode.FLANK, profile + " " + mind.mode());
        }
    }

    // ------------------------------------------------------------ Salas, vueltas y esquivar

    @Test
    void inARoomItKnowsWhereTheyAreButKeepsItsWay() {
        hunting = true;
        players.add(player(ANA, 0, -9).visible(false).build());
        assertEquals(ANA, decide("coward").target(), "detrás de un muro y a su espalda");
        health = 0.2;
        now += 500;
        decide("coward");
        assertEquals(Mode.FLEE, mind.mode(), "y el cobarde sigue huyendo");
    }

    @Test
    void inARoomNobodyLeftIsNobody() {
        hunting = true;
        fightWithAna(6, "brute");
        players.clear();
        assertEquals(Act.NONE, decide("brute").act());
        assertNull(mind.target());
    }

    @Test
    void orbitsAtItsDistanceAndThenGoesIn() {
        arena = true;
        fightWithAna(4, "duelist");
        Decision decision = decide("duelist");
        assertEquals(Mode.CIRCLE, mind.mode());
        for (Vec goal : decision.goals()) {
            assertEquals(4, goal.flat(new Vec(0, 64, 4)), 0.01);
        }
        now += 2600;
        assertEquals(Act.ATTACK, decide("duelist").act(), "entra");
        now += 1500;
        assertEquals(Act.ATTACK, decide("duelist").act(), "y se queda un momento");
        now += 1000;
        assertEquals(Act.MOVE, decide("duelist").act(), "y vuelve a girar");
    }

    @Test
    void orbitGoesNearFirstAndTurnsBackIfStuck() {
        arena = true;
        fightWithAna(14, "duelist");
        assertEquals(Act.ATTACK, decide("duelist").act(), "de lejos, se acerca");
        players.set(0, player(ANA, 0, 4).build());
        double before = decide("duelist").goals().getFirst().x();
        moving = false;
        now += 1000;
        assertTrue(before * decide("duelist").goals().getFirst().x() < 0, "contra una pared, por el otro lado");
    }

    @Test
    void orbitPunishesEating() {
        arena = true;
        fightWithAna(4, "duelist");
        players.set(0, player(ANA, 0, 4).eating(true).build());
        assertEquals(Act.ATTACK, decide("duelist").act());
    }

    @Test
    void dodgesWhenAimedAtAndNotAllTheTime() {
        fightWithAna(10, "assassin");
        players.set(0, player(ANA, 0, 10).yaw(180).aiming(true).build());
        Decision first = decide("assassin");
        assertEquals(Act.DODGE, first.act());
        assertEquals(ANA, first.target());
        assertEquals(0, first.goals().getFirst().z(), 0.01, "a un lado, ni adelante ni atrás");
        now += 500;
        assertNotEquals(Act.DODGE, decide("assassin").act());
        now += 5000;
        Decision second = decide("assassin");
        assertEquals(Act.DODGE, second.act());
        assertTrue(first.goals().getFirst().x() * second.goals().getFirst().x() < 0, "no siempre al mismo lado");
    }

    @Test
    void doesNotDodgeWhoLooksElsewhere() {
        fightWithAna(10, "assassin");
        players.set(0, player(ANA, 0, 10).yaw(0).aiming(true).build());
        assertNotEquals(Act.DODGE, decide("assassin").act());
    }

    @Test
    void theOneWhoHealsIsPreferredByWhoAsksForIt() {
        arena = true;
        players.add(player(ANA, 0, 6).build());
        players.add(player(LUIS, 1, 8).eating(true).build());
        assertEquals(LUIS, decide("predator").target());
        mind = new Mind(self);
        assertEquals(ANA, decide("juggernaut").target());
    }

    // ------------------------------------------------------------ Bordes

    @Test
    void onTopOfEachOtherNothingIsNaN() {
        for (String profile : List.of("brute", "archer", "pack", "assassin", "coward", "stalker", "boss", "duelist",
                "warlord", "commander", "skirmisher", "juggernaut", "predator", "beast", "berserk", "bodyguard", "flyer",
                "slime", "dragon")) {
            mind = new Mind(self);
            players.clear();
            players.add(player(ANA, 0, 0).yaw(180).blocking(true).aiming(true).build());
            mind.turn(new Squads.Turn(false, 0));
            health = 0.1;
            for (int i = 0; i < 20; i++) {
                now += 500;
                for (Vec goal : decide(profile).goals()) {
                    assertTrue(Double.isFinite(goal.x()) && Double.isFinite(goal.z()), profile);
                }
            }
            health = 1;
        }
    }

    @Test
    void ignoredTargetIsLeftAloneForAWhile() {
        players.add(player(ANA, 0, 6).build());
        mind.ignore(ANA, now + 5000);
        assertNull(after("brute", 1000).target());
        now += 6000;
        decide("brute");
        assertEquals(ANA, after("brute", 1000).target());
    }

    // ------------------------------------------------------------

    // ------------------------------------------------------------ 33-37: seguir el rastro

    @Test
    void s33_followsTheWayYouWereGoing() {
        losesAna("brute", 0);
        assertNear(new Vec(0, 64, 20), arrives("brute", 0, 13.5), 0.1);
        assertEquals(Mode.SEARCH, mind.mode());
        assertNear(new Vec(-5.74, 64, 22.19), arrives("brute", 0, 19.5), 0.1);
        assertNear(new Vec(5.74, 64, 22.19), arrives("brute", -5.5, 22), 0.1);
        assertTrue(arrives("brute", 5.5, 22).flat(new Vec(0, 64, 14)) < 7.1, "y luego alrededor, como siempre");
    }

    /** Al doblar todavía sabe un momento por dónde va: sigue por ahí, y no por donde venía. */
    @Test
    void s33_aroundTheCorner() {
        run("brute", 0, 6, 0, 4);
        players.set(0, player(ANA, 2, 14).visible(false).build());
        now += 500;
        decide("brute");
        players.set(0, player(ANA, 2, 30).visible(false).build());
        now += 1000;
        assertNear(new Vec(2, 64, 14), decide("brute").goals().getFirst(), 0.1);
        assertNear(new Vec(8, 64, 14), arrives("brute", 1.5, 14), 0.1);
    }

    @Test
    void s34_whatItDidNotSeeItDoesNotKnow() {
        losesAna("brute", 0);
        players.set(0, player(ANA, -20, 14).visible(false).build());
        assertNear(new Vec(0, 64, 20), arrives("brute", 0, 13.5), 0.1);
    }

    @Test
    void s33_theNextOneIfItCannotGetThere() {
        losesAna("brute", 0);
        arrives("brute", 0, 13.5);
        moving = false;
        now += 1100;
        assertNear(new Vec(-5.74, 64, 22.19), decide("brute").goals().getFirst(), 0.1);
    }

    @Test
    void s35_standingStillIsLookedForAround() {
        fightWithAna(14, "brute");
        players.set(0, player(ANA, 20, 14).visible(false).build());
        now += 1500;
        decide("brute");
        assertTrue(arrives("brute", 0, 13.5).flat(new Vec(0, 64, 14)) < 5);
    }

    @Test
    void s35_whatItHearsLaterMakesTheTrailOld() {
        losesAna("brute", 0);
        mind.heard(ANA, new Vec(10, 64, 14), now);
        assertNear(new Vec(10, 64, 14), arrives("brute", 0, 13.5), 0.1);
        assertTrue(arrives("brute", 9.5, 14).flat(new Vec(10, 64, 14)) < 5);
    }

    @Test
    void s35_withoutTheKeyItLooksAround() {
        losesAna("boss", 0);
        assertTrue(arrives("boss", 0, 13.5).flat(new Vec(0, 64, 14)) < 5);
    }

    @Test
    void s36_theyFanOut() {
        losesAna("brute", 1);
        assertNear(new Vec(-4.24, 64, 18.24), arrives("brute", 0, 13.5), 0.1);
        mind = new Mind(new Vec(0, 64, 0));
        self = new Vec(0, 64, 0);
        losesAna("brute", 5);
        assertTrue(arrives("brute", 0, 13.5).flat(new Vec(0, 64, 14)) < 5, "de la sexta en adelante, alrededor");
    }

    @Test
    void s37_theTrailDoesNotLeaveItsArea() {
        losesAna("guard", 0);
        assertNear(new Vec(0, 64, 20), arrives("guard", 0, 13.5), 0.1);
        assertTrue(arrives("guard", 0, 19.5).flat(new Vec(0, 64, 0)) <= 20);
    }

    // ------------------------------------------------------------ 38-41: cortar el paso

    @Test
    void s38_cutsYouOff() {
        Decision decision = run("pack", -8, 10, 4, 0);
        assertEquals(Act.MOVE, decision.act());
        assertEquals(Mode.INTERCEPT, mind.mode());
        assertEquals(ANA, decision.target());
        assertNear(new Vec(4.8, 64, 10), decision.goals().getFirst(), 0.1);
    }

    @Test
    void s38_theWaitingOnesCircleAhead() {
        mind.turn(new Squads.Turn(false, 90));
        Decision decision = run("pack", -8, 10, 4, 0);
        assertEquals(Mode.CIRCLE, mind.mode());
        assertEquals(4.5, decision.goals().getFirst().flat(new Vec(3.2, 64, 10)), 0.1);
    }

    @Test
    void s38_walkingSlowlyIsNotCut() {
        assertEquals(Act.ATTACK, run("pack", -2.6, 10, 1.3, 0).act());
    }

    @Test
    void s38_upCloseItJustFights() {
        assertEquals(Act.ATTACK, run("pack", -8, 3, 4, 0).act());
    }

    @Test
    void s39_straightAwayOrTowardsItIsNotCut() {
        assertEquals(Act.ATTACK, run("pack", 0, 4, 0, 4).act());
        assertEquals(Act.ATTACK, run("pack", 0, 14, 0, -4).act());
    }

    @Test
    void s40_afterATeleportItGoesStraight() {
        run("pack", -8, 10, 4, 0);
        players.set(0, player(ANA, 12, 10).build());
        now += 500;
        assertEquals(Act.ATTACK, decide("pack").act());
    }

    @Test
    void s41_stuckOnTheWayItGoesStraight() {
        run("pack", -8, 10, 4, 0);
        moving = false;
        players.set(0, player(ANA, 2, 10).build());
        now += 500;
        assertEquals(Act.ATTACK, decide("pack").act());
        moving = true;
        for (int i = 0; i < 3; i++) {
            players.set(0, player(ANA, 4 - i * 0.1, 10 + i * 0.1).build());
            now += 500;
            assertEquals(Act.ATTACK, decide("pack").act());
        }
    }

    @Test
    void s41_withoutAWayToHimItDoesNotCut() {
        blocked = true;
        assertFalse(run("pack", -8, 10, 4, 0).act() == Act.MOVE);
    }

    @Test
    void aNewTargetHasItsOwnHeading() {
        run("pack", -8, 10, 4, 0);
        players.set(0, player(ANA, 2, 10).build());
        players.add(player(LUIS, 0, 8).build());
        mind.hurt(LUIS, new Vec(0, 64, 8), 50, now);
        now += 5000;
        Decision decision = decide("pack");
        assertEquals(LUIS, decision.target());
        assertEquals(Act.ATTACK, decision.act());
    }

    @Test
    void bossesDoNotCut() {
        for (String profile : List.of("berserk", "stalker", "predator", "boss", "juggernaut", "duelist")) {
            mind = new Mind(new Vec(0, 64, 0));
            run(profile, -8, 10, 4, 0);
            assertNotEquals(Mode.INTERCEPT, mind.mode(), profile);
        }
    }

    // ------------------------------------------------------------ 42-47: entrar por el lado libre

    @Test
    void s42_goesInByTheFreeSide() {
        fightWithAna(8, "brute");
        crowd(ANA);
        Decision decision = decide("brute");
        assertEquals(Act.MOVE, decision.act());
        assertEquals(Mode.SURROUND, mind.mode());
        assertEquals(ANA, decision.target());
        Vec ana = new Vec(0, 64, 8);
        Vec goal = decision.goals().getFirst();
        assertEquals(4, goal.flat(ana), 0.01);
        assertEquals(65, Math.abs(Vec.turn(ana.angleTo(self), ana.angleTo(goal))), 0.1);

        self = goal;
        now += 500;
        goal = decide("brute").goals().getFirst();
        assertEquals(0, goal.z() - 8, 0.01, "hasta el centro de ese lado, no hasta el borde");
        self = goal;
        now += 500;
        assertEquals(Act.ATTACK, decide("brute").act(), "ya está en su lado: entra");
    }

    @Test
    void s42_keepsTheSideItChose() {
        fightWithAna(8, "brute");
        crowd(ANA);
        Vec first = decide("brute").goals().getFirst();
        self = new Vec(first.x() / 4, 64, 2);
        now += 500;
        assertTrue(decide("brute").goals().getFirst().x() * first.x() > 0, "no cambia de idea por el camino");
    }

    @Test
    void s42_cuttingTheCornerItDoesNotGiveUp() {
        fightWithAna(8, "brute");
        crowd(ANA);
        double side = Math.signum(decide("brute").goals().getFirst().x());
        self = new Vec(1.8 * side, 64, 6);
        now += 500;
        assertEquals(Mode.SURROUND, mind(decide("brute")), "a menos de 3 bloques, pero a medio camino");
    }

    @Test
    void s42_upCloseItDoesNotStartGoingAround() {
        fightWithAna(8, "brute");
        crowd(ANA);
        self = new Vec(0, 64, 5.5);
        assertEquals(Act.ATTACK, decide("brute").act());
    }

    @Test
    void s42_theSideWithFewer() {
        fightWithAna(8, "brute");
        crowd(ANA);
        allies.add(new Ally(new UUID(1, 3), new Vec(2, 64, 8), false, 1, ANA));
        assertTrue(decide("brute").goals().getFirst().x() < 0);
    }

    /** Deciden a la vez, y su distancia cambia mientras rodean: el lado sale de su puesto en el grupo. */
    @Test
    void s42_theyDoNotAllPickTheSameSide() {
        List<Long> sides = new ArrayList<>();
        for (int place = 0; place < 4; place++) {
            mind = new Mind(new Vec(0, 64, 0));
            mind.place(place);
            players.clear();
            allies.clear();
            fightWithAna(8, "brute");
            crowd(ANA);
            decide("brute");
            sides.add(Math.floorMod(Math.round(mind.surroundSide), 360L));
        }
        assertEquals(3, new java.util.HashSet<>(sides.subList(0, 3)).size(), sides.toString());
        assertEquals(sides.get(0), sides.get(3));
    }

    @Test
    void s42_oneInFrontIsNotACrowd() {
        fightWithAna(8, "brute");
        crowd(ANA);
        allies.removeLast();
        assertEquals(Act.ATTACK, decide("brute").act());
    }

    @Test
    void s42_theOthersMustBeAfterTheSamePlayer() {
        fightWithAna(8, "brute");
        crowd(LUIS);
        assertEquals(Act.ATTACK, decide("brute").act());
    }

    @Test
    void s42_allSidesTakenItGoesStraight() {
        fightWithAna(8, "brute");
        crowd(ANA);
        for (Vec at : List.of(new Vec(2, 64, 8), new Vec(2, 64, 8.5), new Vec(-2, 64, 8), new Vec(-2, 64, 8.5),
                new Vec(0, 64, 10), new Vec(0.5, 64, 10))) {
            allies.add(new Ally(UUID.randomUUID(), at, false, 1, ANA));
        }
        assertEquals(Act.ATTACK, decide("brute").act());
    }

    @Test
    void s43_inACorridorItEndsUpGoingStraight() {
        fightWithAna(8, "brute");
        crowd(ANA);
        assertEquals(Mode.SURROUND, mind(decide("brute")));
        now += 5100;
        assertEquals(Act.ATTACK, decide("brute").act());
        now += 3000;
        assertEquals(Act.ATTACK, decide("brute").act(), "y no vuelve a empezar");
    }

    /** Los golpes de las de delante lo echan hacia atrás: el rodeo de antes ya no sirve. */
    @Test
    void s42_pushedAwayTheyGoAroundAgain() {
        s43_inACorridorItEndsUpGoingStraight();
        pushedBack(5);
        assertEquals(Mode.SURROUND, mind(decide("brute")));
    }

    /** A su paso de siempre no adelanta a quien van echando hacia atrás. */
    @Test
    void s42_goingAroundItHurries() {
        fightWithAna(8, "brute");
        crowd(ANA);
        assertEquals(1.6, decide("brute").speed(), 0.001);
    }

    @Test
    void s42_aStepBackIsNotAnotherPlace() {
        s43_inACorridorItEndsUpGoingStraight();
        pushedBack(2);
        assertEquals(Act.ATTACK, decide("brute").act());
    }

    @Test
    void s42_whoGotToItsSideCanGoAroundLater() {
        s42_goesInByTheFreeSide();
        now += 6000;
        self = new Vec(0, 64, 0);
        assertEquals(Mode.SURROUND, mind(decide("brute")));
    }

    @Test
    void s42_whoRunsAwayIsChased() {
        s43_inACorridorItEndsUpGoingStraight();
        for (int i = 1; i <= 6; i++) {
            now += 500;
            players.set(0, player(ANA, 0, 8 + 2 * i).build());
            self = new Vec(0, 64, 2 * i);
            allies.clear();
            allies.add(new Ally(new UUID(1, 1), new Vec(-0.5, 64, 6 + 2 * i), false, 1, ANA));
            allies.add(new Ally(new UUID(1, 2), new Vec(0.5, 64, 6 + 2 * i), false, 1, ANA));
            assertEquals(Act.ATTACK, decide("brute").act());
        }
    }

    /** Ana, y las dos que le pegan, tantos bloques más allá, a paso de empujón. */
    private void pushedBack(double blocks) {
        for (int i = 1; i <= 4; i++) {
            now += 700;
            players.set(0, player(ANA, 0, 8 + blocks * i / 4).build());
            self = new Vec(0, 64, blocks * i / 4);
            allies.clear();
            allies.add(new Ally(new UUID(1, 1), new Vec(-0.5, 64, 6 + blocks * i / 4), false, 1, ANA));
            allies.add(new Ally(new UUID(1, 2), new Vec(0.5, 64, 6 + blocks * i / 4), false, 1, ANA));
            decide("brute");
        }
    }

    @Test
    void aNewTargetStartsAgain() {
        s43_inACorridorItEndsUpGoingStraight();
        players.set(0, player(LUIS, 0, 8).build());
        allies.clear();
        crowd(LUIS);
        assertEquals(Mode.SURROUND, mind(after("brute", 1000)));
    }

    @Test
    void s47_eatingOnTheRunIsNotCutOff() {
        run("pack", -8, 10, 4, 0);
        players.set(0, player(ANA, 2, 10).eating(true).build());
        now += 500;
        assertEquals(Act.ATTACK, decide("pack").act());
    }

    @Test
    void s47_eatingStillInvites() {
        fightWithAna(8, "brute");
        crowd(ANA);
        players.set(0, player(ANA, 0, 8).eating(true).build());
        assertEquals(Act.ATTACK, decide("brute").act());
    }

    @Test
    void s42_withoutTheKeyItGoesStraight() {
        fightWithAna(8, "bodyguard");
        crowd(ANA);
        assertEquals(Act.ATTACK, decide("bodyguard").act());
    }

    /** Dos compañeras pegándole por este lado. */
    private void crowd(UUID target) {
        allies.add(new Ally(new UUID(1, 1), new Vec(-0.5, 64, 6), false, 1, target));
        allies.add(new Ally(new UUID(1, 2), new Vec(0.5, 64, 6), false, 1, target));
    }

    private Mode mind(Decision ignored) {
        return mind.mode();
    }

    /** Ana huye recto hacia el sur y desaparece en (0, 14). */
    private void losesAna(String profile, int place) {
        run(profile, 0, 6, 0, 4);
        mind.place(place);
        players.set(0, player(ANA, 10, 14).visible(false).build());
        now += 1500;
        assertNear(new Vec(0, 64, 14), decide(profile).goals().getFirst(), 0.1);
    }

    /** Llega a ese sitio: a dónde va después. */
    private Vec arrives(String profile, double x, double z) {
        self = new Vec(x, 64, z);
        now += 500;
        return decide(profile).goals().getFirst();
    }

    /** Ana corre a esa velocidad (bloques por segundo) durante cinco decisiones: acaba en (x + 2vx, z + 2vz). */
    private Decision run(String profile, double x, double z, double vx, double vz) {
        Decision decision = null;
        for (int i = 0; i < 5; i++) {
            now += 500;
            players.clear();
            players.add(player(ANA, x + vx * i / 2, z + vz * i / 2).build());
            decision = decide(profile);
        }
        return decision;
    }

    private void fightWithAna(double z, String profile) {
        players.add(player(ANA, 0, z).build());
        decide(profile);
        now += 1000;
        assertEquals(ANA, decide(profile).target());
        assertFalse(mind.mode() == Mode.IDLE);
    }

    private Decision after(String profile, long millis) {
        decide(profile);
        now += millis;
        return decide(profile);
    }

    private Decision decide(String profile) {
        return Brain.decide(profile(profile), mind, new Situation(self, 0, health, 16, ranged, ownSenses, controllable,
                attacking, arena, hunting, moving, blocked, vanilla, List.copyOf(players), List.copyOf(allies),
                List.copyOf(blasts)), now, () -> 0.3);
    }

    /** Los del jar, y {@code guard}: un bruto con zona. */
    static AiProfile profile(String id) {
        var yaml = YamlConfiguration.loadConfiguration(
                new java.io.File("src/main/resources/ai/" + (id.equals("guard") ? "brute" : id) + ".yml"));
        if (id.equals("guard")) {
            yaml.set("home.radius", 20);
        }
        return new AiParser().parse(yaml);
    }

    private static void assertNear(Vec expected, Vec actual, double margin) {
        assertTrue(expected.distance(actual) <= margin, expected + " y era " + actual);
    }

    private static Builder player(UUID id, double x, double z) {
        return new Builder(id, x, z);
    }

    /** Un jugador a la vista, callado, sano y mirando al sur (de espaldas a la criatura si está delante). */
    private static final class Builder {
        private final UUID id;
        private final double x;
        private final double z;
        private double y = 64;
        private double yaw;
        private boolean visible = true;
        private boolean loud;
        private boolean blocking;
        private boolean aiming;
        private boolean eating;

        private Builder(UUID id, double x, double z) {
            this.id = id;
            this.x = x;
            this.z = z;
        }

        private Builder y(double value) {
            y = value;
            return this;
        }

        private Builder yaw(double value) {
            yaw = value;
            return this;
        }

        private Builder visible(boolean value) {
            visible = value;
            return this;
        }

        private Builder loud(boolean value) {
            loud = value;
            return this;
        }

        private Builder blocking(boolean value) {
            blocking = value;
            return this;
        }

        private Builder aiming(boolean value) {
            aiming = value;
            return this;
        }

        private Builder eating(boolean value) {
            eating = value;
            return this;
        }

        private Candidate build() {
            return new Candidate(id, new Vec(x, y, z), yaw, visible, loud, 1, blocking, aiming, eating);
        }
    }

}
