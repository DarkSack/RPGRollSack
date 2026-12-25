package com.sack.rpgroll.mobs.ai;

import com.sack.rpgroll.mobs.ai.Squads.Fighter;
import com.sack.rpgroll.mobs.ai.Squads.Shift;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
        assertTrue(new Shift().turns(List.of(), 2, 3000, 0).isEmpty());
    }

    // ------------------------------------------------------------ Con intención

    private final Shift shift = new Shift();

    /** Cinco alrededor; el jugador mira a las de {@code watched}. */
    private static List<Fighter> five(Integer... watched) {
        return IntStream.range(0, 5).mapToObj(i -> new Fighter(new UUID(0, i), 5, List.of(watched).contains(i))).toList();
    }

    private Set<UUID> chosen(List<Fighter> fighters, long now) {
        Set<UUID> attackers = new HashSet<>();
        shift.turns(fighters, 2, 3000, now).forEach((id, turn) -> {
            if (turn.attacks()) {
                attackers.add(id);
            }
        });
        return attackers;
    }

    @Test
    void s13_theSameNumberAttacksAndTheRestSpreadAround() {
        assertEquals(2, chosen(five(0, 1, 2, 3, 4), 0).size());
        Set<Double> angles = new HashSet<>();
        shift.turns(five(), 2, 3000, 100).values().forEach(turn -> angles.add(turn.angle()));
        assertEquals(5, angles.size());
    }

    @Test
    void s14_fewOfThemAllAttackAlsoWithIntent() {
        assertEquals(1, chosen(around(1, 5), 0).size());
        assertEquals(2, chosen(around(2, 5), 0).size());
    }

    @Test
    void s13_theFarOnesComeCloserWithoutATurn() {
        List<Fighter> fighters = new java.util.ArrayList<>(around(3, 4));
        fighters.add(new Fighter(new UUID(1, 0), 30));
        for (long now = 0; now < 15_000; now += 3000) {
            Set<UUID> attackers = chosen(fighters, now);
            assertEquals(3, attackers.size());
            assertTrue(attackers.contains(new UUID(1, 0)));
        }
    }

    @Test
    void s44_oneInFrontAndOneBehind() {
        Set<UUID> attackers = chosen(five(3), 0);
        assertEquals(2, attackers.size());
        assertTrue(attackers.contains(new UUID(0, 3)), "la que mira, para que se fije en ella");
    }

    @Test
    void s44_everybodyGetsATurn() {
        Set<UUID> all = new HashSet<>();
        for (long now = 0; now < 9000; now += 3000) {
            Set<UUID> attackers = chosen(five(3), now);
            assertEquals(2, attackers.size());
            all.addAll(attackers);
        }
        assertEquals(5, all.size());
    }

    @Test
    void s45_turningAroundDoesNotChangeTheTurn() {
        Set<UUID> before = chosen(five(3), 0);
        assertEquals(before, chosen(five(0, 1), 2900));
        assertNotEquals(before, chosen(five(0, 1), 3000));
    }

    @Test
    void aFallenOneIsReplacedAtOnce() {
        Set<UUID> before = chosen(five(3), 0);
        UUID fallen = before.stream().filter(id -> !id.equals(new UUID(0, 3))).findFirst().orElseThrow();
        Set<UUID> after = chosen(five(3).stream().filter(fighter -> !fighter.id().equals(fallen)).toList(), 500);
        assertEquals(2, after.size());
        assertTrue(after.contains(new UUID(0, 3)), "la otra sigue");
    }

    @Test
    void withOnlyOneSlotItIsWhoeverWaitedMost() {
        Set<UUID> all = new HashSet<>();
        for (long now = 0; now < 15_000; now += 3000) {
            shift.turns(five(3), 1, 3000, now).forEach((id, turn) -> {
                if (turn.attacks()) {
                    all.add(id);
                }
            });
        }
        assertEquals(5, all.size());
    }

}
