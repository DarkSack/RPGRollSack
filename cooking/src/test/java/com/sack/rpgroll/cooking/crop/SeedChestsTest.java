package com.sack.rpgroll.cooking.crop;

import org.bukkit.NamespacedKey;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.LootTable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static com.sack.rpgroll.cooking.model.ItemRef.own;
import static com.sack.rpgroll.cooking.item.Live.count;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SeedChestsTest {

    private final Garden g = new Garden();
    private final SeedChests chests = new SeedChests(() -> g.service.kitchen(), new Random(3));

    private List<ItemStack> open(String table, boolean plugin, int times) {
        List<ItemStack> loot = new ArrayList<>();
        LootTable generated = mock(LootTable.class);
        when(generated.getKey()).thenReturn(NamespacedKey.fromString(table));
        LootGenerateEvent e = mock(LootGenerateEvent.class);
        when(e.getLootTable()).thenReturn(generated);
        when(e.isPlugin()).thenReturn(plugin);
        when(e.getLoot()).thenReturn(loot);
        for (int i = 0; i < times; i++) {
            chests.onLoot(e);
        }
        return loot;
    }

    @Test
    void onlyInItsChests() {
        List<ItemStack> found = open("minecraft:chests/nether_bridge", false, 200);
        assertTrue(found.size() > 20 && found.size() < 60, found.size() + "");
        assertEquals(java.util.Set.of(own("ember_root_seeds")), count(found.toArray(ItemStack[]::new)).keySet());
        assertTrue(open("minecraft:chests/simple_dungeon", false, 200).isEmpty());
        assertTrue(open("minecraft:gameplay/fishing", false, 200).isEmpty());
        assertTrue(open("otro:chests/nether_bridge", false, 200).isEmpty());
        assertTrue(open("minecraft:chests/nether_bridge", true, 200).isEmpty(), "llenado por otro plugin");
    }
}
