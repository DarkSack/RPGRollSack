package com.sack.rpgroll.utilities.registry;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UtilitiesItemsTest {
    private final UtilitiesItems items = new UtilitiesItems(null);
    private final ItemStack stack = mock(ItemStack.class);
    private final ItemMeta meta = mock(ItemMeta.class);
    private final PersistentDataContainer pdc = mock(PersistentDataContainer.class);

    UtilitiesItemsTest() {
        when(stack.getItemMeta()).thenReturn(meta);
        when(meta.getPersistentDataContainer()).thenReturn(pdc);
    }

    @Test void idOfReadsPdc() {
        when(pdc.get(new NamespacedKey("rpgroll_utilities", "id"), PersistentDataType.STRING)).thenReturn("crusher");
        assertEquals(Optional.of("crusher"), items.idOf(stack));
    }

    @Test void idOfReadsPdcNotNameOrModel() {
        when(meta.hasItemModel()).thenReturn(true);
        when(meta.getItemModel()).thenReturn(new NamespacedKey("rpgroll_utilities", "crusher"));
        when(meta.hasDisplayName()).thenReturn(true);
        assertEquals(Optional.empty(), items.idOf(stack));
    }

    @Test void idOfNullItemIsEmpty() {
        assertEquals(Optional.empty(), items.idOf(null));
    }

    @Test void typeNameUsesTheLangKeyOrFallsBackToTheId() {
        var lang = mock(com.sack.rpgroll.common.lang.LangManager.class);
        when(lang.raw("device.crusher.name")).thenReturn("Trituradora");
        when(lang.raw("device.ghost.name")).thenReturn("device.ghost.name"); // sin texto: LangManager devuelve la clave
        assertEquals("Trituradora", UtilitiesItems.typeName(lang, "crusher"));
        assertEquals("ghost", UtilitiesItems.typeName(lang, "ghost"));
    }

    @Test void boundItemLoreShowsCharge() {
        var lang = mock(com.sack.rpgroll.common.lang.LangManager.class);
        var line = mock(net.kyori.adventure.text.Component.class);
        when(lang.component("item.device.charge", "stored", "5,000", "capacity", "10,000")).thenReturn(line);
        var type = mock(com.sack.rpgroll.utilities.api.DeviceType.class);
        when(type.energy()).thenReturn(new com.sack.rpgroll.utilities.api.EnergySpec(10_000, 100, 100,
                com.sack.rpgroll.utilities.api.EnergyRole.STORAGE, 0));
        assertEquals(java.util.List.of(line), UtilitiesItems.chargeLore(lang, type, 5_000));
        assertEquals(java.util.List.of(), UtilitiesItems.chargeLore(lang, mock(com.sack.rpgroll.utilities.api.DeviceType.class), 5_000));
    }
}
