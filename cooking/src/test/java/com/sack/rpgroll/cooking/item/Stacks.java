package com.sack.rpgroll.cooking.item;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Ítems simulados: sin servidor no hay ItemStack de verdad. */
public final class Stacks {

    private Stacks() {
    }

    public static ItemStack plain(Material type, int amount) {
        ItemStack item = mock(ItemStack.class);
        when(item.getType()).thenReturn(type);
        when(item.getAmount()).thenReturn(amount);
        return item;
    }

    public static ItemMeta withMeta(ItemStack item) {
        ItemMeta meta = mock(ItemMeta.class);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(pdc.isEmpty()).thenReturn(true);
        when(meta.getPersistentDataContainer()).thenReturn(pdc);
        when(item.hasItemMeta()).thenReturn(true);
        when(item.getItemMeta()).thenReturn(meta);
        when(item.getPersistentDataContainer()).thenReturn(pdc);
        return meta;
    }

    public static ItemStack own(String id, int amount) {
        ItemStack item = plain(Material.TRIAL_KEY, amount);
        PersistentDataContainer pdc = withMeta(item).getPersistentDataContainer();
        when(pdc.isEmpty()).thenReturn(false);
        when(pdc.get(new NamespacedKey("rpgroll_cooking", "id"), PersistentDataType.STRING)).thenReturn(id);
        return item;
    }
}
