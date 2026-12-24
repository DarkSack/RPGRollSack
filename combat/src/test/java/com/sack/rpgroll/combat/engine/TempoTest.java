package com.sack.rpgroll.combat.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.HitShape;

import org.junit.jupiter.api.Test;

class TempoTest {

    private static AttackDef attack(int windup, int hits, int interval, int recovery) {
        return AttackDef.builder("a", HitShape.arc(3, 90, 2)).windup(windup).hits(hits).hitInterval(interval)
                .recovery(recovery).build();
    }

    @Test
    void theUsualRhythmLeavesTheAttackAlone() {
        AttackDef attack = attack(3, 1, 1, 5);
        assertSame(attack, new Tempo().apply(attack, 1));
    }

    @Test
    void twiceAsFastTakesHalfTheTicks() {
        AttackDef fast = new Tempo().apply(attack(4, 3, 4, 8), 2);
        assertEquals(2, fast.windup());
        assertEquals(2, fast.hitInterval());
        assertEquals(10, fast.ticks());
    }

    /** Un 5 % en ataques de ocho ticks no llega a un tick cada vez, pero a la larga se cobra entero. */
    @Test
    void aSmallBonusAddsUpOverManyAttacks() {
        Tempo tempo = new Tempo();
        AttackDef attack = attack(3, 1, 1, 5);
        int ticks = 0;
        for (int i = 0; i < 100; i++) {
            int one = tempo.apply(attack, 1.05).ticks();
            assertTrue(one == 7 || one == 8, "dura " + one);
            ticks += one;
        }
        assertEquals(800 / 1.05, ticks, 1);
    }

    /** Con ataques de dos ticks no se puede bajar más: lo que sobra no se acumula sin fin. */
    @Test
    void whatCannotBeShortenedIsNotOwedForever() {
        Tempo tempo = new Tempo();
        for (int i = 0; i < 50; i++) {
            assertEquals(2, tempo.apply(attack(1, 1, 1, 1), 2).ticks());
        }
        assertEquals(8, tempo.apply(attack(4, 1, 1, 12), 2).ticks(), 1);
    }

    @Test
    void theWeaponDoesNotCountButThePercentagesDo() {
        // Una espada (4 − 2,4) con un 20 % del atributo y un 10 % de la Lib.
        assertEquals(1.32, Tempo.of(1.6 * 1.2, 1.6, 10, 0.5, 2), 1e-9);
        assertEquals(1, Tempo.of(1.6, 1.6, 0, 0.5, 2), 1e-9);
        assertEquals(2, Tempo.of(1.6, 1.6, 900, 0.5, 2), 1e-9);
        assertEquals(0.5, Tempo.of(0.1, 1.6, 0, 0.5, 2), 1e-9);
        assertEquals(1, Tempo.of(0, 0, 0, 0.5, 2), 1e-9);
    }
}
