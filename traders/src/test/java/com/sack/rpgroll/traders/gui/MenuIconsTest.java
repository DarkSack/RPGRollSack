package com.sack.rpgroll.traders.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

import java.time.Duration;
import java.util.List;

class MenuIconsTest {

    /** Cuánto falta, sin la hora del servidor, que no es la del jugador. Nunca dice menos de lo que queda. */
    @ParameterizedTest
    @CsvSource({"100,1 h 40 min", "1560,1 d 2 h", "1440,1 d", "60,1 h", "1,1 min", "0,<1 min", "-5,<1 min"})
    void aSpanHasAtMostTwoUnits(long minutes, String text) {
        assertEquals(text, MenuIcons.span(Duration.ofMinutes(minutes)));
    }

    @Test
    void aSpanRoundsUp() {
        assertEquals("2 min", MenuIcons.span(Duration.ofSeconds(61)));
        assertEquals("<1 min", MenuIcons.span(Duration.ofSeconds(20)));
        assertEquals("1 h", MenuIcons.span(Duration.ofSeconds(59 * 60 + 30)));
    }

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
