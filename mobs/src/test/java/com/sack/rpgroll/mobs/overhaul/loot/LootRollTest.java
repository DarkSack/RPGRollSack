package com.sack.rpgroll.mobs.overhaul.loot;

import com.sack.rpgroll.mobs.core.LootScope;
import com.sack.rpgroll.mobs.core.LootType;
import com.sack.rpgroll.mobs.core.MobLootEntry;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LootRollTest {

    private static MobLootEntry entry(String ref, int min, int max, double chance) {
        return new MobLootEntry(LootType.ITEM, ref, min, max, chance, 0, LootScope.SHARED);
    }

    @Test
    void chanceFilters() {
        LootTable table = new LootTable("t", List.of(entry("a", 1, 1, 35), entry("b", 1, 1, 100)), false, false);
        // rng 0.5 → 50 %: falla el 35 %, pasa el 100 %.
        List<LootRoll.Rolled> rolled = LootRoll.roll(table, () -> 0.5, (min, max) -> min);
        assertEquals(1, rolled.size());
        assertEquals("b", rolled.get(0).entry().reference());
    }

    @Test
    void amountsInRange() {
        LootTable table = new LootTable("t", List.of(entry("a", 1, 2, 100)), false, false);
        List<LootRoll.Rolled> rolled = LootRoll.roll(table, () -> 0.0, (min, max) -> max);
        assertEquals(2, rolled.get(0).amount());
    }

    @Test
    void emptyTable() {
        assertTrue(LootRoll.roll(new LootTable("t", List.of(), false, false), () -> 0.0, (a, b) -> a).isEmpty());
    }
}
