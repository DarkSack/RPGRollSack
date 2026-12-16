package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.mobs.overhaul.variant.VariantDefinition;
import com.sack.rpgroll.mobs.overhaul.variant.VariantSpawn;

import org.junit.jupiter.api.Test;

import java.util.Iterator;
import java.util.List;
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

    @Test
    void pickRespectsWeights() {
        List<VariantDefinition> list = List.of(variant("a", 1, 1), variant("b", 1, 3));
        // peso total 4: 0.1*4=0.4 → a; 0.5*4=2 → b. Segunda tirada 0 → pasa la probabilidad.
        assertEquals("a", VariantPicker.pick(list, seq(0.1, 0.0)).orElseThrow().id());
        assertEquals("b", VariantPicker.pick(list, seq(0.5, 0.0)).orElseThrow().id());
    }

    @Test
    void chanceRollRejects() {
        assertTrue(VariantPicker.pick(List.of(variant("a", 0.15, 1)), seq(0.0, 0.2)).isEmpty());
        assertTrue(VariantPicker.pick(List.of(variant("a", 0.15, 1)), seq(0.0, 0.1)).isPresent());
    }

    @Test
    void emptyListEmpty() {
        assertTrue(VariantPicker.pick(List.of(), seq()).isEmpty());
    }
}
