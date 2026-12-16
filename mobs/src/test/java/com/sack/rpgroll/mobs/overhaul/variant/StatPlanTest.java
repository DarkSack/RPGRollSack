package com.sack.rpgroll.mobs.overhaul.variant;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatPlanTest {

    private static VariantDefinition variant(Map<String, Double> stats, Map<String, Double> multipliers) {
        return new VariantDefinition("v", "CREEPER", "creeper", null, null, null, stats, multipliers, null, null,
                null, null, false, null, null, null, null, true, null, null);
    }

    @Test
    void absoluteHealthBecomesAddDifference() {
        List<StatChange> plan = StatPlan.compute(Map.of("MAX_HEALTH", 20.0), variant(Map.of("health", 24.0), null));
        assertEquals(List.of(new StatChange("MAX_HEALTH", "ADD_NUMBER", 4.0)), plan);
    }

    @Test
    void multiplierBecomesScalar() {
        List<StatChange> plan = StatPlan.compute(Map.of("MOVEMENT_SPEED", 0.25),
                variant(null, Map.of("movement", 1.05)));
        assertEquals(1, plan.size());
        assertEquals("MOVEMENT_SPEED", plan.get(0).attribute());
        assertEquals("MULTIPLY_SCALAR_1", plan.get(0).operation());
        assertEquals(0.05, plan.get(0).amount(), 1e-9);
    }

    @Test
    void noStatsNoChanges() {
        assertTrue(StatPlan.compute(Map.of("MAX_HEALTH", 20.0), variant(null, null)).isEmpty());
    }

    @Test
    void attributeMissingOnEntityIsSkipped() {
        assertTrue(StatPlan.compute(Map.of("MAX_HEALTH", 20.0), variant(Map.of("damage", 5.0), null)).isEmpty());
    }

    @Test
    void cleanupListsAllAttributes() {
        assertEquals(List.of("MAX_HEALTH", "ATTACK_DAMAGE", "ARMOR", "KNOCKBACK_RESISTANCE", "FOLLOW_RANGE", "SCALE",
                "MOVEMENT_SPEED"), StatPlan.cleanup());
    }

    /** Un solo modificador por atributo: la clave es la misma y el segundo pisaba al primero. */
    @Test
    void absoluteAndMultiplierMergeIntoOneChange() {
        List<StatChange> plan = StatPlan.compute(Map.of("MOVEMENT_SPEED", 0.25),
                variant(Map.of("movement", 0.3), Map.of("movement", 1.1)));
        assertEquals(1, plan.size());
        assertEquals("ADD_NUMBER", plan.get(0).operation());
        assertEquals(0.08, plan.get(0).amount(), 1e-9);
    }
}
