package com.sack.rpgroll.mobs.attack;

import com.sack.rpgroll.mobs.attack.AttackDefinition.Shape;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AttackPickerTest {

    private static final AttackDefinition NEAR = attack("near", 10, 0, 5);
    private static final AttackDefinition FAR = attack("far", 30, 0, 20);

    static AttackDefinition attack(String id, double weight, double min, double max) {
        return new AttackDefinition(id, weight, 0, min, max, Shape.CIRCLE, false, 4, 2, 90, 2, 8, 24, "CRIT", null, null,
                List.of(), List.of(), List.of());
    }

    private static String pick(Map<String, Double> weights, double distance, Set<String> cooling, List<String> last,
            double random) {
        return AttackPicker.pick(List.of(NEAR, FAR), weights, distance, cooling::contains, last, Moment.NONE, () -> random)
                .map(AttackDefinition::id).orElse("-");
    }

    @Test
    void byWeight() {
        assertEquals("near", pick(Map.of(), 3, Set.of(), List.of(), 0.24));
        assertEquals("far", pick(Map.of(), 3, Set.of(), List.of(), 0.26));
    }

    @Test
    void phaseWeightWins() {
        assertEquals("near", pick(Map.of("far", 0.0), 3, Set.of(), List.of(), 0.99));
        assertEquals("near", pick(Map.of("near", 90.0), 3, Set.of(), List.of(), 0.7));
    }

    @Test
    void outOfRangeOrCoolingDownIsOut() {
        assertEquals("far", pick(Map.of(), 10, Set.of(), List.of(), 0));
        assertEquals("near", pick(Map.of(), 3, Set.of("far"), List.of(), 0.99));
    }

    @Test
    void neverThreeInARow() {
        assertEquals("near", pick(Map.of(), 3, Set.of(), List.of("far", "far"), 0.99));
        assertEquals("far", pick(Map.of(), 3, Set.of(), List.of("near", "far"), 0.99));
    }

    @Test
    void threeInARowIfItIsTheOnlyOne() {
        assertEquals("far", pick(Map.of(), 10, Set.of(), List.of("far", "far"), 0.5));
    }

    @Test
    void nothingFits() {
        assertEquals("-", pick(Map.of(), 30, Set.of(), List.of(), 0.5));
    }

}
