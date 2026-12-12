package com.sack.rpgroll.recipes.index;

import org.bukkit.Color;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Los iconos de fluido de Utilities comparten modelo y solo cambia su tinte: no son el mismo ítem. */
class ItemKeysTest {
    static ItemMeta icon(String model, Color... colors) {
        ItemMeta meta = mock(ItemMeta.class);
        when(meta.getItemModel()).thenReturn(NamespacedKey.fromString(model));
        if (colors.length > 0) {
            CustomModelDataComponent data = mock(CustomModelDataComponent.class);
            when(data.getColors()).thenReturn(List.of(colors));
            when(meta.hasCustomModelDataComponent()).thenReturn(true);
            when(meta.getCustomModelDataComponent()).thenReturn(data);
        }
        return meta;
    }

    @Test void twoTintsOfTheSameModelAreDifferentItems() {
        String water = ItemKeys.modelKey(icon("rpgroll_utilities:fluid", Color.fromRGB(0x3F76E4)));
        String lava = ItemKeys.modelKey(icon("rpgroll_utilities:fluid", Color.fromRGB(0xE85A12)));
        assertNotEquals(water, lava);
        assertEquals(water, ItemKeys.modelKey(icon("rpgroll_utilities:fluid", Color.fromRGB(0x3F76E4))));
    }

    @Test void aModelWithoutTintKeepsItsPlainKey() {
        assertEquals("model:itemsadder:ruby", ItemKeys.modelKey(icon("itemsadder:ruby")));
    }
}
