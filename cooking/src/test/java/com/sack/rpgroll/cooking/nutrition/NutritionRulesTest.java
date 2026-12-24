package com.sack.rpgroll.cooking.nutrition;

import com.sack.rpgroll.cooking.nutrition.NutritionRules.Level;
import com.sack.rpgroll.cooking.plan.Bundled;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import com.sack.rpgroll.cooking.registry.Fixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NutritionRulesTest {

    private final NutritionRules rules = Bundled.get().nutrition();

    private static Nutrients all(double value) {
        Nutrients out = Nutrients.ZERO;
        for (Nutrient n : Nutrient.values()) {
            out = out.with(n, value);
        }
        return out;
    }

    @Test
    void levels() {
        assertEquals(Level.LOW, rules.level(all(14.9), false));
        assertEquals(Level.NORMAL, rules.level(all(15), false));
        assertEquals(Level.NORMAL, rules.level(all(39.9), false));
        assertEquals(Level.BALANCED, rules.level(all(40), false));
        assertEquals(Level.BALANCED, rules.level(all(74.9), false));
        assertEquals(Level.EXCELLENT, rules.level(all(75), false));
        assertEquals(Level.NORMAL, rules.level(all(90).with(Nutrient.FRUIT, 20), false));
        assertEquals(Level.EXCELLENT, rules.level(all(90).with(Nutrient.HYDRATION, 0), false));
        assertEquals(Level.LOW, rules.level(all(90).with(Nutrient.HYDRATION, 0), true));
    }

    /** Sin archivo o con una cifra absurda, las de fábrica, que son las del jar. */
    @Test
    void badNumbersFallBack(@TempDir Path folder) throws IOException {
        ContentRegistry bad = Fixture.load(folder, "nutrition.yml", """
                start: 400
                gain: patata
                levels: {balanced: 80, excellent: 60}
                variety: {streak: [8, 4]}
                raw:
                  "no es un ítem": {fruit: 1}
                  "minecraft:egg": {protein: -3}
                  "minecraft:apple": {frutas: 1}
                foods:
                  milk: {hunger: 2, protein: 1}
                """);
        assertEquals(List.of("start", "gain", "levels", "variety.streak", "no es un ítem", "minecraft:egg", "minecraft:apple", "milk"),
                bad.problems().stream().map(p -> p.args().getFirst()).toList());
        NutritionRules read = bad.nutrition();
        assertEquals(rules.start(), read.start());
        assertEquals(rules.gain(), read.gain());
        assertEquals(rules.balanced(), read.balanced());
        assertEquals(rules.excellent(), read.excellent());
        assertEquals(rules.streak(), read.streak());
        assertEquals(rules.hearts(), read.hearts());
        assertEquals(rules.loss(), read.loss());
        assertEquals(rules.penalties(), read.penalties());
    }
}
