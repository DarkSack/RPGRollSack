package com.sack.rpgroll.dungeons.engine;

import com.sack.rpgroll.dungeons.core.DungeonLootEntry;
import com.sack.rpgroll.dungeons.core.LootScope;
import com.sack.rpgroll.dungeons.core.LootType;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LootScalingTest {

    private static DungeonLootEntry entry(LootType type, int min, int max, double chance) {
        return new DungeonLootEntry(type, "x", min, max, chance, LootScope.SHARED);
    }

    @Test
    void aUniqueItemGetsMoreChanceAndNeverASecondCopy() {
        DungeonLootEntry sword = entry(LootType.ITEM, 1, 1, 30);
        assertEquals(60, LootScaling.chance(sword, 2));
        assertEquals(1, LootScaling.amount(sword, 1, 2));
    }

    @Test
    void chanceNeverGoesOverOneHundred() {
        assertEquals(100, LootScaling.chance(entry(LootType.ITEM, 1, 1, 80), 2));
    }

    @Test
    void materialsAndMoneyGetMoreAmountWithTheSameChance() {
        DungeonLootEntry iron = entry(LootType.ITEM, 2, 5, 60);
        assertEquals(60, LootScaling.chance(iron, 1.5));
        assertEquals(6, LootScaling.amount(iron, 4, 1.5));
        assertEquals(150, LootScaling.amount(entry(LootType.MONEY, 100, 100, 100), 100, 1.5));
    }

    @Test
    void aLowMultiplierStillGivesOne() {
        assertEquals(1, LootScaling.amount(entry(LootType.ITEM, 1, 3, 100), 1, 0.1));
    }

    @Test
    void commandsDoNotChange() {
        DungeonLootEntry command = entry(LootType.COMMAND, 1, 1, 50);
        assertEquals(50, LootScaling.chance(command, 2));
        assertEquals(1, LootScaling.amount(command, 1, 2));
    }
}
