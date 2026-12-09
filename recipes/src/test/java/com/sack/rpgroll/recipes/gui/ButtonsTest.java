package com.sack.rpgroll.recipes.gui;

import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ButtonsTest {

    /**
     * El ícono de una estación de otro plugin lleva su modelo en los componentes del ítem: el botón tiene que salir de
     * una copia de ese ítem, no de un ítem nuevo de su material (que se ve como el bloque portador).
     */
    @Test
    void elBotonDeUnItemEsUnaCopiaConNombreYLore() {
        ItemStack icon = mock(ItemStack.class), copy = mock(ItemStack.class);
        ItemMeta meta = mock(ItemMeta.class);
        when(icon.clone()).thenReturn(copy);
        when(copy.getItemMeta()).thenReturn(meta);
        Component name = Component.text("Solidificadora");
        List<Component> lore = List.of(Component.text("Origen: RPGRoll-Utilities"));

        ItemStack out = Buttons.of(icon, name, lore);

        assertSame(copy, out);
        verify(meta).displayName(name);
        verify(meta).lore(lore);
        verify(copy).setItemMeta(meta);
        verify(icon, never()).setItemMeta(meta);
    }
}
