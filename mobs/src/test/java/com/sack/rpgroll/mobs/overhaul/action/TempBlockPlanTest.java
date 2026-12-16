package com.sack.rpgroll.mobs.overhaul.action;

import static org.junit.jupiter.api.Assertions.assertFalse;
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

    /** Los bloques se ponen un tick después, con el cráter ya hecho: la decisión de la explosión viaja con ellos. */
    @Test
    void laterKeepsTheExplosionDecision() {
        Runnable[] later = new Runnable[2];
        int[] placed = new int[2];
        ExplosionScope.run(0, false, () -> later[0] = ExplosionScope.later(() ->
                placed[0] = TempBlockPlan.cells(CANDIDATES, Set.of(), true, true, c -> true, 10).size()));
        ExplosionScope.run(5, false, () -> later[1] = ExplosionScope.later(() ->
                placed[1] = TempBlockPlan.cells(CANDIDATES, Set.of(), true, true, c -> true, 10).size()));
        later[0].run();
        later[1].run();
        assertEquals(0, placed[0]);
        assertEquals(4, placed[1]);
    }

    /** Una variante que no rompe bloques vacía la lista ella misma: eso no es una protección. */
    @Test
    void ownHarmlessExplosionStillAllowsTempBlocks() {
        assertTrue(ExplosionScope.allowsBlocks(0, false, true));
        assertTrue(ExplosionScope.allowsBlocks(3, false, false));
        assertFalse(ExplosionScope.allowsBlocks(0, false, false));
        assertFalse(ExplosionScope.allowsBlocks(3, true, true));
    }
}
