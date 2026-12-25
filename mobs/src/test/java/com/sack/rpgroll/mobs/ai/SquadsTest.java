package com.sack.rpgroll.mobs.ai;

import com.sack.rpgroll.mobs.ai.Squads.Fighter;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SquadsTest {

    private static List<Fighter> around(int count, double distance) {
        return IntStream.range(0, count).mapToObj(i -> new Fighter(new UUID(0, i), distance)).toList();
    }

    private static Set<UUID> attackers(List<Fighter> fighters, long now) {
        Set<UUID> attackers = new HashSet<>();
        Squads.turns(fighters, 2, 3000, now).forEach((id, turn) -> {
            if (turn.attacks()) {
                attackers.add(id);
            }
        });
        return attackers;
    }

    @Test
    void s13_onlySomeAttackAndTheyTakeTurns() {
        Set<UUID> all = new HashSet<>();
        for (long now = 0; now < 15_000; now += 3000) {
            Set<UUID> attackers = attackers(around(5, 5), now);
            assertEquals(2, attackers.size());
            all.addAll(attackers);
        }
        assertEquals(5, all.size(), "a todos les toca");
    }

    @Test
    void s13_theRestSpreadAround() {
        Set<Double> angles = new HashSet<>();
        Squads.turns(around(6, 5), 2, 3000, 0).values().forEach(turn -> angles.add(turn.angle()));
        assertEquals(6, angles.size());
    }

    @Test
    void s14_fewOfThemAllAttack() {
        assertEquals(1, attackers(around(1, 5), 0).size());
        assertEquals(2, attackers(around(2, 5), 0).size());
    }

    @Test
    void s13_turnsAreNotWastedOnTheFarOnes() {
        List<Fighter> fighters = new java.util.ArrayList<>(around(3, 4));
        fighters.add(new Fighter(new UUID(1, 0), 30));
        fighters.add(new Fighter(new UUID(1, 1), 30));
        for (long now = 0; now < 15_000; now += 3000) {
            Set<UUID> attackers = attackers(fighters, now);
            assertEquals(2, attackers.stream().filter(id -> id.getMostSignificantBits() == 0).count());
            assertTrue(attackers.contains(new UUID(1, 0)), "el que está lejos se acerca sin gastar turno");
        }
    }

    @Test
    void nobody() {
        assertTrue(Squads.turns(List.of(), 2, 3000, 0).isEmpty());
    }

}
