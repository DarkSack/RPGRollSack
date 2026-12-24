package com.sack.rpgroll.utilities.block;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LootTableTest {
    private static Map<String, Integer> fish() {
        Map<String, Integer> out = new LinkedHashMap<>();
        out.put("COD", 60);
        out.put("SALMON", 25);
        out.put("PUFFERFISH", 15);
        return out;
    }

    private final LootTable loot = new LootTable(0.10, 0.05, fish(), Map.of("STICK", 1), Map.of("SADDLE", 1));

    @Test void theFirstRollPicksTheList() {
        assertEquals("STICK", loot.draw(0.05, 0));
        assertEquals("SADDLE", loot.draw(0.12, 0));
        assertEquals("COD", loot.draw(0.5, 0));
        assertEquals("COD", loot.draw(0.151, 0));
    }

    @Test void theSecondFollowsTheWeights() {
        assertEquals("COD", loot.draw(0.5, 0.599));
        assertEquals("SALMON", loot.draw(0.5, 0.6));
        assertEquals("SALMON", loot.draw(0.5, 0.849));
        assertEquals("PUFFERFISH", loot.draw(0.5, 0.85));
        assertEquals("PUFFERFISH", loot.draw(0.5, 0.999));
    }
}
