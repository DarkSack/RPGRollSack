package com.sack.rpgroll.combat.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.combat.engine.Fighter.Press;
import com.sack.rpgroll.combat.engine.Fighter.Signal;
import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.HitShape;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

class FighterTest {

    private static final AttackDef CUT = AttackDef.builder("cut", HitShape.arc(3, 90, 1.5))
            .windup(3).recovery(8).build();
    private static final AttackDef FLURRY = AttackDef.builder("flurry", HitShape.arc(3, 90, 1.5))
            .windup(2).hits(3).hitInterval(2).recovery(4).build();

    private final Fighter fighter = new Fighter(new Fighter.Timing(2, 4));

    /** Avanza de {@code from} a {@code to} (incluidos) y apunta «tick:señal» de lo que no es NONE. */
    private List<String> run(long from, long to) {
        List<String> out = new ArrayList<>();
        for (long t = from; t <= to; t++) {
            Signal s = fighter.tick(t);
            if (s != Signal.NONE) {
                out.add(t + ":" + s);
            }
        }
        return out;
    }

    private void light(long tick) {
        fighter.begin(CUT, "sword", true, 3, 12, tick);
    }

    @Test
    void strikesAfterWindupAndEndsAfterRecovery() {
        assertEquals(Press.START, fighter.press(100));
        light(100);
        assertEquals(List.of("103:STRIKE", "111:FINISHED"), run(101, 130));
        assertTrue(fighter.idle());
    }

    @Test
    void multiHitStrikesEveryInterval() {
        fighter.begin(FLURRY, "sword", true, 1, 12, 0);
        assertEquals(List.of("2:STRIKE", "4:STRIKE", "6:STRIKE", "10:FINISHED"), run(1, 20));
    }

    @Test
    void twoPacketsOfTheSameClickCountOnce() {
        assertEquals(Press.START, fighter.press(100));
        light(100);
        assertEquals(Press.IGNORED, fighter.press(100));
        assertEquals(Press.IGNORED, fighter.press(101));
    }

    @Test
    void clickNearTheEndChainsTheNextAttack() {
        fighter.press(0);
        light(0);
        run(1, 7);
        assertEquals(Press.BUFFERED, fighter.press(8));
        assertEquals(List.of("11:CHAIN"), run(8, 11));
    }

    @Test
    void earlyClickIsIgnored() {
        fighter.press(0);
        light(0);
        run(1, 4);
        assertEquals(Press.IGNORED, fighter.press(5));
        assertEquals(List.of("11:FINISHED"), run(5, 11));
    }

    @Test
    void comboAdvancesInsideTheWindowAndWraps() {
        assertEquals(0, fighter.nextCombo("sword", 3, 0));
        light(0);
        run(1, 11);
        assertEquals(1, fighter.nextCombo("sword", 3, 23), "el último tick de la ventana (11 + 12)");
        assertEquals(0, fighter.nextCombo("sword", 3, 24));
        light(20);
        run(21, 31);
        light(32);
        run(33, 43);
        assertEquals(0, fighter.nextCombo("sword", 3, 44), "tras el tercero vuelve al primero");
    }

    @Test
    void anotherWeaponRestartsTheCombo() {
        light(0);
        run(1, 11);
        assertEquals(0, fighter.nextCombo("axe", 3, 12));
    }

    @Test
    void heavyAttackRestartsTheCombo() {
        light(0);
        run(1, 11);
        fighter.begin(CUT, "sword", false, 3, 12, 12);
        run(13, 23);
        assertEquals(0, fighter.nextCombo("sword", 3, 24));
    }

    @Test
    void interruptDuringWindupCancelsTheStrikeAndLocks() {
        light(0);
        run(1, 1);
        assertTrue(fighter.interrupt(5, 0, 1));
        assertEquals(Press.IGNORED, fighter.press(2));
        assertEquals(List.of("6:FINISHED"), run(2, 20));
        assertEquals(0, fighter.nextCombo("sword", 3, 7));
    }

    @Test
    void interruptDoesNothingAfterTheStrikeOrWhenUnstoppable() {
        light(0);
        run(1, 3);
        assertFalse(fighter.interrupt(5, 0, 3));
        Fighter heavy = new Fighter(new Fighter.Timing(2, 4));
        heavy.begin(AttackDef.builder("h", HitShape.slam(2, 2)).windup(10).unstoppable(true).build(),
                "hammer", false, 1, 12, 0);
        assertFalse(heavy.interrupt(5, 0, 1));
    }

    /** Un espadón contra una daga: un golpe cada 7 ticks y él sin dejar de pulsar. */
    @Test
    void fastHitsDoNotStopASlowWeaponForever() {
        Fighter slow = new Fighter(new Fighter.Timing(2, 5));
        AttackDef sweep = AttackDef.builder("sweep", HitShape.slam(2, 2)).windup(7).recovery(13).build();
        int strikes = 0;
        for (long t = 1; t <= 240; t++) {
            if (slow.tick(t) == Fighter.Signal.STRIKE) {
                strikes++;
            }
            if (t % 7 == 0) {
                slow.interrupt(8, 30, t);
            }
            if (slow.idle() && slow.press(t) == Press.START) {
                slow.begin(sweep, "greatsword", true, 3, 18, t);
            }
        }
        assertTrue(strikes >= 6, "solo pega " + strikes + " veces en 12 s");
    }

    @Test
    void staggerCutsAnyPhaseAndLocks() {
        fighter.begin(FLURRY, "sword", true, 3, 12, 0);
        run(1, 2);
        assertEquals(Fighter.Phase.ACTIVE, fighter.phase());
        fighter.stagger(10, 2);
        assertEquals(Press.IGNORED, fighter.press(5));
        assertEquals(List.of("12:FINISHED"), run(3, 30), "no salen los golpes que faltaban");
        assertEquals(0, fighter.nextCombo("sword", 3, 13));
        assertEquals(Press.START, fighter.press(31));
    }

    @Test
    void staggerAlsoLocksSomeoneWhoWasNotAttacking() {
        fighter.stagger(8, 100);
        assertEquals(Press.IGNORED, fighter.press(103));
        assertEquals(List.of("108:FINISHED"), run(101, 120));
        assertEquals(Press.START, fighter.press(121));
    }

    @Test
    void recoveryCanBeCutButNotTheWindup() {
        light(0);
        assertFalse(fighter.inRecovery());
        run(1, 3);
        assertTrue(fighter.inRecovery());
    }

    @Test
    void cancelLeavesItIdleWithoutCombo() {
        light(0);
        fighter.cancel();
        assertTrue(fighter.idle());
        assertEquals(List.of(), run(1, 20));
        assertEquals(0, fighter.nextCombo("sword", 3, 1));
    }
}
