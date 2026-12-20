package com.sack.rpgroll.traders.gui;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;

class MenuIconsTest {

    /** Sin esto, el icono de una espada enseña su daño, y el de un saco, que está vacío. */
    @Test
    void anIconHidesWhatTheGameSaysOfItsMaterial() {
        ItemStack item = mock(ItemStack.class);
        ItemMeta meta = mock(ItemMeta.class);
        Material sword = mock(Material.class); // isItem() de uno de verdad pide el servidor
        when(sword.isItem()).thenReturn(true);
        when(item.getItemMeta()).thenReturn(meta);
        try (MockedStatic<ItemStack> items = mockStatic(ItemStack.class)) {
            items.when(() -> ItemStack.of(any())).thenReturn(item);
            MenuIcons.icon(sword, Component.text("Caza"), List.of());
        }
        verify(meta).addItemFlags(ItemFlag.values());
    }
}
