package com.sack.rpgroll.mobs.overhaul.spawn;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExtraSpawnRuleTest {

    private static ExtraSpawnRule rule(double chance) {
        return new ExtraSpawnRule("soul", null, "NETHER", List.of("minecraft:soul_sand_valley"), chance,
                "soul_creeper", 16, true);
    }

    @Test
    void matchesEnvironmentAndBiome() {
        assertTrue(rule(1).matches("world_nether", "NETHER", "minecraft:soul_sand_valley"));
        assertFalse(rule(1).matches("world_nether", "NETHER", "minecraft:basalt_deltas"));
        assertFalse(rule(1).matches("world", "NORMAL", "minecraft:soul_sand_valley"));
    }

    @Test
    void chanceRejects() {
        List<ExtraSpawnRule> rules = List.of(rule(0.1));
        assertTrue(ExtraSpawnManager.select(rules, "w", "NETHER", "minecraft:soul_sand_valley", () -> 0.5).isEmpty());
        assertEquals(1, ExtraSpawnManager.select(rules, "w", "NETHER", "minecraft:soul_sand_valley", () -> 0.05)
                .size());
    }

    @Test
    void disabledNeverSelected() {
        ExtraSpawnRule off = new ExtraSpawnRule("x", null, null, List.of(), 1, "v", 16, false);
        assertTrue(ExtraSpawnManager.select(List.of(off), "w", "NORMAL", "minecraft:plains", () -> 0.0).isEmpty());
    }

    @Test
    void parseFromYaml() throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("""
                id: soul_valley_creeper
                environment: nether
                biomes: [soul_sand_valley]
                chance: 0.05
                variant: soul_creeper
                radius: 12
                """);

        ExtraSpawnRule rule = new ExtraSpawnRuleParser().parse(config);

        assertEquals("soul_valley_creeper", rule.id());
        assertEquals("NETHER", rule.environment());
        assertEquals(List.of("minecraft:soul_sand_valley"), rule.biomes());
        assertEquals(0.05, rule.chance(), 1e-9);
        assertEquals("soul_creeper", rule.variant());
        assertEquals(12, rule.radius());
        assertTrue(rule.enabled());
    }

    private static ExtraSpawnRule parse(String more) throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.loadFromString("{id: r, variant: v, chance: 1, biomes: [forest]" + more + "}");
        return new ExtraSpawnRuleParser().parse(config);
    }

    @Test
    void noPlaceIsLikeBefore() throws Exception {
        ExtraSpawnRule rule = parse("");
        assertNull(rule.place());
        assertEquals(1, rule.groupMin());
        assertEquals(1, rule.groupMax());
        assertEquals(0, rule.minPlayerDistance());
        assertTrue(ExtraSpawnManager.select(List.of(rule), "w", "NORMAL", "minecraft:plains", () -> 0.0).isEmpty());
    }

    @Test
    void groupReadsANumberOrARange() throws Exception {
        assertEquals(3, parse(", group: 3").groupMin());
        assertEquals(3, parse(", group: 3").groupMax());
        assertEquals(2, parse(", group: [2, 4]").groupMin());
        assertEquals(4, parse(", group: [2, 4]").groupMax());
        assertThrows(IllegalArgumentException.class, () -> parse(", group: [4, 2]"));
        assertThrows(IllegalArgumentException.class, () -> parse(", group: muchos"));
    }

    @Test
    void unknownPlaceFails() throws Exception {
        assertEquals(SpawnPlace.WATER, parse(", place: water").place());
        assertEquals(24, parse(", place: water").minPlayerDistance());
        String message = assertThrows(IllegalArgumentException.class, () -> parse(", place: sky")).getMessage();
        assertTrue(message.contains("SURFACE") && message.contains("'r'"), message);
    }
}
