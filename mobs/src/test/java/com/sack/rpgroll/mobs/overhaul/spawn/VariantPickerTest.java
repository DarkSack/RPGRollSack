package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantSpawn;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.DoubleSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VariantPickerTest {

    static VariantDefinition variant(String id, double chance, double weight) {
        return new VariantDefinition(id, "CREEPER", "creeper", null, null, new VariantSpawn(chance, null, weight, null),
                null, null, null, null, null, null, false, null, null, null, null, true, null, null);
    }

    private static DoubleSupplier seq(double... values) {
        Iterator<Double> it = java.util.Arrays.stream(values).boxed().iterator();
        return it::next;
    }

    /** Un creeper arcano (sin bioma, 2 %) no puede comerse la mitad de las apariciones del de las dunas. */
    @Test
    void eachVariantKeepsItsOwnChance() {
        List<VariantDefinition> list = List.of(variant("arcane", 0.02, 1), variant("desert", 0.15, 1));
        Map<String, Integer> seen = new HashMap<>();
        Random random = new Random(20261215);
        int total = 200_000;

        for (int i = 0; i < total; i++) {
            VariantPicker.pick(list, random::nextDouble).ifPresent(v -> seen.merge(v.id(), 1, Integer::sum));
        }

        assertEquals(0.15, seen.get("desert") / (double) total, 0.005);
        assertEquals(0.02, seen.get("arcane") / (double) total, 0.003);
    }

    @Test
    void weightsBreakTies() {
        List<VariantDefinition> list = List.of(variant("a", 1, 1), variant("b", 1, 3));
        // Las dos pasan su probabilidad; peso total 4: 0.1*4=0.4 → a; 0.5*4=2 → b.
        assertEquals("a", VariantPicker.pick(list, seq(0.0, 0.0, 0.1)).orElseThrow().id());
        assertEquals("b", VariantPicker.pick(list, seq(0.0, 0.0, 0.5)).orElseThrow().id());
    }

    @Test
    void chanceRollRejects() {
        assertTrue(VariantPicker.pick(List.of(variant("a", 0.15, 1)), seq(0.2)).isEmpty());
        assertTrue(VariantPicker.pick(List.of(variant("a", 0.15, 1)), seq(0.1, 0.0)).isPresent());
    }

    @Test
    void emptyListEmpty() {
        assertTrue(VariantPicker.pick(List.of(), seq()).isEmpty());
    }
}
