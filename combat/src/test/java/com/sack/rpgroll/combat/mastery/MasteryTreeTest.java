package com.sack.rpgroll.combat.mastery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

class MasteryTreeTest {

    private static MasteryNode node(String id, String branch, int max, int cost, List<String> requires, int branchPoints,
                                    boolean capstone, Map<Bonus, Double> bonus) {
        return new MasteryNode(id, branch, max, cost, requires, branchPoints, capstone, bonus);
    }

    private final MasteryTree tree = new MasteryTree(List.of(
            node("edge", "offense", 3, 1, List.of(), 0, false, Map.of(Bonus.DAMAGE, 0.015)),
            node("ferocity", "offense", 2, 1, List.of("edge"), 3, false, Map.of(Bonus.DAMAGE, 0.025)),
            node("berserk", "offense", 1, 2, List.of(), 5, true, Map.of(Bonus.DAMAGE, 0.04)),
            node("bulwark", "defense", 3, 1, List.of(), 0, false, Map.of(Bonus.GUARD, 0.08)),
            node("fortress", "defense", 1, 2, List.of(), 3, true, Map.of(Bonus.GUARD, 0.15, Bonus.PARRY, 1.0))));

    @Test
    void aNodeNeedsPointsItsParentAndPointsInItsBranch() {
        assertEquals(MasteryTree.Check.OK, tree.check(Map.of(), "edge", 5));
        assertEquals(MasteryTree.Check.NO_POINTS, tree.check(Map.of(), "edge", 0));
        assertEquals(MasteryTree.Check.MISSING_PARENT, tree.check(Map.of(), "ferocity", 5));
        assertEquals(MasteryTree.Check.BRANCH_POINTS, tree.check(Map.of("edge", 1), "ferocity", 5));
        assertEquals(MasteryTree.Check.OK, tree.check(Map.of("edge", 3), "ferocity", 5));
        assertEquals(MasteryTree.Check.MAX_RANK, tree.check(Map.of("edge", 3), "edge", 5));
        assertEquals(MasteryTree.Check.UNKNOWN, tree.check(Map.of(), "nope", 5));
    }

    @Test
    void onlyOneCapstone() {
        var ranks = Map.of("edge", 3, "ferocity", 2, "bulwark", 3, "berserk", 1);
        assertEquals(MasteryTree.Check.OTHER_CAPSTONE, tree.check(ranks, "fortress", 5));
        assertEquals(MasteryTree.Check.NO_POINTS, tree.check(Map.of("bulwark", 3), "fortress", 1), "cuesta 2");
    }

    @Test
    void bonusesAddUpByRank() {
        var ranks = Map.of("edge", 3, "ferocity", 1, "fortress", 1);
        assertEquals(0.07, tree.bonus(ranks, Bonus.DAMAGE), 1e-9);
        assertEquals(1.0, tree.bonus(ranks, Bonus.PARRY), 1e-9);
        assertEquals(6, tree.spent(ranks));
        assertEquals(0, tree.bonus(Map.of("gone", 3), Bonus.DAMAGE), "un nodo que ya no existe no da nada");
    }

    @Test
    void rejectsAParentThatDoesNotExist() {
        assertThrows(IllegalArgumentException.class, () -> new MasteryTree(List.of(
                node("a", "x", 1, 1, List.of("ghost"), 0, false, Map.of()))));
    }
}
