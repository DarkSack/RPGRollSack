package com.sack.rpgroll.mobs.overhaul.action;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TempBlockPlanTest {

    private static final List<int[]> CANDIDATES = List.of(new int[]{0, 64, 0}, new int[]{1, 64, 0},
            new int[]{2, 64, 0}, new int[]{3, 64, 0});

    @Test
    void noGriefingNoBlocks() {
        assertTrue(TempBlockPlan.cells(CANDIDATES, Set.of(), false, true, c -> true, 10).isEmpty());
    }

    @Test
    void skipsProtected() {
        List<int[]> cells = TempBlockPlan.cells(CANDIDATES, Set.of(TempBlockPlan.key(1, 64, 0)), true, true,
                c -> true, 10);
        assertEquals(3, cells.size());
        assertTrue(cells.stream().noneMatch(c -> c[0] == 1));
    }

    @Test
    void onlyAirRespected() {
        List<int[]> cells = TempBlockPlan.cells(CANDIDATES, Set.of(), true, true, c -> c[0] % 2 == 0, 10);
        assertEquals(2, cells.size());
        assertEquals(4, TempBlockPlan.cells(CANDIDATES, Set.of(), true, false, c -> false, 10).size());
    }

    @Test
    void capsAtMax() {
        assertEquals(2, TempBlockPlan.cells(CANDIDATES, Set.of(), true, true, c -> true, 2).size());
    }

    @Test
    void emptyExplosionListMeansNothing() {
        ExplosionScope.run(0, false, () ->
                assertTrue(TempBlockPlan.cells(CANDIDATES, Set.of(), true, true, c -> true, 10).isEmpty()));
        ExplosionScope.run(5, true, () ->
                assertTrue(TempBlockPlan.cells(CANDIDATES, Set.of(), true, true, c -> true, 10).isEmpty()));
        ExplosionScope.run(5, false, () ->
                assertEquals(4, TempBlockPlan.cells(CANDIDATES, Set.of(), true, true, c -> true, 10).size()));
    }
}
