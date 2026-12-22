package com.sack.rpgroll.mobs.overhaul.elite;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ElitePickerTest {

    private final Random random = new Random(7);

    static EliteDefinition elite(String id, double weight) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("id", id);
        yaml.set("weight", weight);
        return new EliteParser().parse(yaml);
    }

    private static List<EliteDefinition> pool(String... ids) {
        return Arrays.stream(ids).map(id -> elite(id, 1)).toList();
    }

    private List<String> pick(List<EliteDefinition> pool, int count, List<Set<String>> forbidden) {
        return ElitePicker.pick(pool, count, forbidden, chosen -> true, random::nextDouble).stream()
                .map(EliteDefinition::id).toList();
    }

    @Test
    void picksByWeight() {
        List<EliteDefinition> pool = List.of(elite("a", 3), elite("b", 1));
        Map<String, Integer> times = new TreeMap<>();
        for (int i = 0; i < 4000; i++) {
            times.merge(pick(pool, 1, List.of()).getFirst(), 1, Integer::sum);
        }
        assertEquals(3000, times.get("a"), 150);
    }

    @Test
    void zeroWeightNeverComesOut() {
        assertEquals(List.of("a"), pick(List.of(elite("a", 1), elite("b", 0)), 2, List.of()));
        assertEquals(List.of(), pick(List.of(elite("b", 0)), 1, List.of()));
    }

    @Test
    void neverTwice() {
        for (int i = 0; i < 200; i++) {
            List<String> chosen = pick(pool("a", "b", "c", "d"), 3, List.of());
            assertEquals(3, new HashSet<>(chosen).size());
        }
    }

    @Test
    void neverAForbiddenSet() {
        Set<List<String>> seen = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            List<String> chosen = pick(pool("a", "b", "c"), 3, List.of(Set.of("a", "b", "c")));
            assertEquals(2, chosen.size());
            seen.add(chosen.stream().sorted().toList());
        }
        assertEquals(3, seen.size());
    }

    @Test
    void triesAnotherWhenItDoesNotFit() {
        for (int i = 0; i < 50; i++) {
            assertEquals(List.of("b"), ElitePicker.pick(pool("a", "b"), 1, List.of(),
                    chosen -> chosen.stream().noneMatch(e -> e.id().equals("a")), random::nextDouble).stream()
                    .map(EliteDefinition::id).toList());
        }
    }

    @Test
    void fewerWhenNothingFits() {
        assertEquals(1, ElitePicker.pick(pool("a", "b", "c"), 3, List.of(), chosen -> chosen.size() < 2,
                random::nextDouble).size());
    }

    @Test
    void anEmptyPoolGivesNothing() {
        assertTrue(pick(List.of(), 2, List.of()).isEmpty());
    }

}
