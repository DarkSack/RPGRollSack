package com.sack.rpgroll.cooking.chef;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChefRulesTest {

    static final ChefRules RULES = ChefRules.read(new YamlConfiguration());

    private static Chef after(int times, String id) {
        Chef chef = new Chef();
        for (int i = 0; i < times; i++) {
            chef.cooked(id, 0, 0, RULES.last());
        }
        return chef;
    }

    @Test
    void theBundledFileIsTheDefault() {
        assertEquals(RULES, ChefRules.read(YamlConfiguration.loadConfiguration(new java.io.InputStreamReader(
                getClass().getResourceAsStream("/progression.yml"), java.nio.charset.StandardCharsets.UTF_8))));
    }

    @Test
    void levelsGoFromOneToFifty() {
        assertEquals(1, RULES.level(0));
        assertEquals(1, RULES.level(49));
        assertEquals(2, RULES.level(50));
        assertEquals(2, RULES.level(111));
        assertEquals(3, RULES.level(112));
        assertEquals(49, RULES.level(RULES.total(50) - 1));
        assertEquals(50, RULES.level(RULES.total(50)));
        assertEquals(50, RULES.level(Long.MAX_VALUE));
    }

    @Test
    void moreStepsGiveMoreAndADishMoreThanAPreparation() {
        Chef chef = new Chef();
        assertEquals(3, RULES.gain(chef, "salt", false, 1, 1));
        assertEquals(6, RULES.gain(chef, "dough", false, 4, 1));
        assertEquals(13, RULES.gain(chef, "loaf", true, 4, 1));
        assertEquals(26, RULES.gain(chef, "loaf", true, 4, 2));
    }

    @Test
    void repeatingGivesLessDownToAQuarterAndVaryingBringsItBack() {
        long full = RULES.gain(new Chef(), "loaf", true, 20, 1);
        long before = full;
        for (int times = 1; times <= 15; times++) {
            long now = RULES.gain(after(times, "loaf"), "loaf", true, 20, 1);
            assertTrue(now < before, times + ": " + now);
            before = now;
        }
        assertEquals(Math.round(full / 4.0), before);
        Chef chef = after(20, "loaf");
        assertEquals(before, RULES.gain(chef, "loaf", true, 20, 1));
        for (int i = 0; i < 20; i++) {
            chef.cooked("other" + i, 0, 0, RULES.last());
        }
        assertEquals(full, RULES.gain(chef, "loaf", true, 20, 1));
    }

    @Test
    void aBatchAlwaysGivesSomething() {
        assertEquals(1, RULES.gain(after(20, "salt"), "salt", false, 1, 1));
    }

    @Test
    void ranksComeFromTheBatches() {
        assertEquals(List.of(0, 0, 1, 2, 3, 4, 5, 5), List.of(0, 4, 5, 15, 40, 100, 200, 9999).stream().map(RULES::rank).toList());
        assertEquals(List.of(5, 15, 0), List.of(0, 5, 200).stream().map(RULES::next).toList());
    }

    @Test
    void badNumbersFallBack() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("mastery", List.of(5, 4, 3, 2, 1));
        config.set("level.first", 0);
        config.set("repeat.last", 5000);
        config.set("repeat.floor", 7);
        ChefRules rules = ChefRules.read(config);
        assertEquals(List.of(5, 15, 40, 100, 200), rules.mastery());
        assertEquals(1, rules.first());
        assertEquals(100, rules.last());
        assertEquals(1, rules.floor());
    }
}
