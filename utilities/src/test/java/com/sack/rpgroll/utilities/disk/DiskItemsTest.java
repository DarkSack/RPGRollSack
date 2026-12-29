package com.sack.rpgroll.utilities.disk;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.disk.DiskStore.Ticket;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class DiskItemsTest {
    private final FakeStacks stacks = new FakeStacks();
    private final LangManager lang = mock(LangManager.class, i -> i.getMethod().getReturnType() == Component.class ? Component.text(i.getArguments()[0].toString()) : null);
    private final Map<NamespacedKey, String> data = new HashMap<>();
    private final ItemMeta meta = mock(ItemMeta.class);
    private final ItemStack disk = stacks.of("PAPER#disk", 1);
    private DiskItems items;

    @BeforeEach void meta() {
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        doAnswer(i -> data.put(i.getArgument(0), i.getArgument(2))).when(pdc).set(any(), eq(PersistentDataType.STRING), any());
        when(pdc.get(any(), eq(PersistentDataType.STRING))).thenAnswer(i -> data.get(i.<NamespacedKey>getArgument(0)));
        when(meta.getPersistentDataContainer()).thenReturn(pdc);
        stacks.setup = (k, s) -> { if ("PAPER#disk".equals(k)) when(s.getItemMeta()).thenReturn(meta); };
        stacks.setup.accept("PAPER#disk", disk);
        items = new DiskItems(new UtilitiesItems(lang), lang, stacks, () -> stacks.of("PAPER#disk", 1), id -> "rpgroll_utilities:" + id, Set.of("disk_1k")::contains, Set.of("disk_drive")::contains);
    }

    @Test void itCarriesItsNumberAndItsKey() {
        items.blank("disk_1k");
        assertEquals(Optional.of("disk_1k"), items.type(disk));
        assertTrue(items.ticket(disk).isEmpty());
        verify(meta, never()).setMaxStackSize(anyInt());
        Ticket t = new Ticket(UUID.randomUUID(), "llave:con dos puntos");
        Disk d = new Disk(t.id(), "disk_1k", () -> 1_024, t.key(), stacks, stacks::kind);
        for (int i = 0; i < 9; i++) d.add(stacks.of("STONE#" + i, 1), i + 1, false);
        items.with("disk_1k", t, d);
        assertEquals(Optional.of(t), items.ticket(disk));
        verify(meta).setMaxStackSize(1);
        ArgumentCaptor<List<Component>> all = ArgumentCaptor.captor();
        verify(meta).lore(all.capture());
        List<Component> lore = all.getValue();
        assertEquals(2 + 5 + 1, lore.size(), "bytes, distintos, los cinco con más y cuántos más hay");
    }

    @Test void aTouchedNumberIsNoNumber() {
        items.blank("disk_1k");
        data.put(DiskItems.DISK_KEY, "no-es-un-uuid:x");
        assertTrue(items.ticket(disk).isEmpty());
        assertTrue(items.type(stacks.of("PAPER", 1)).isEmpty());
        assertTrue(items.type(null).isEmpty());
    }

    @Test void whatADiskNeverTakes() {
        assertTrue(items.fits(stacks.of("STONE", 1)));
        assertTrue(items.fits(stacks.of("SHULKER_BOX", 1)), "vacía sí");
        assertFalse(items.fits(stacks.of("SHULKER_BOX#full", 1)));
        assertFalse(items.fits(stacks.of("WRITTEN_BOOK#" + "x".repeat(40_000), 1)));
        items.blank("disk_1k");
        assertTrue(items.fits(disk), "sin número no guarda nada");
        items.with("disk_1k", new Ticket(UUID.randomUUID(), "k"), new Disk(UUID.randomUUID(), "disk_1k", () -> 1, "k", stacks, stacks::kind));
        assertFalse(items.fits(disk));
        data.clear();
        data.put(UtilitiesItems.ID_KEY, "disk_drive");
        assertTrue(items.fits(disk));
        data.put(UtilitiesItems.DEVICE_KEY, UUID.randomUUID().toString());
        assertFalse(items.fits(disk), "una unidad que ya fue puesta puede llevar discos");
        data.put(UtilitiesItems.ID_KEY, "furnace_electric");
        assertTrue(items.fits(disk));
    }

    /** Uno con número se gastaría en la mesa con lo que guarda. */
    @Test void onlyABlankOneIsAnIngredient() {
        items.blank("disk_1k");
        assertEquals(Optional.of("disk_1k"), items.blankId(disk));
        items.with("disk_1k", new Ticket(UUID.randomUUID(), "k"), new Disk(UUID.randomUUID(), "disk_1k", () -> 1, "k", stacks, stacks::kind));
        assertEquals(Optional.empty(), items.blankId(disk));
        assertTrue(new UtilitiesItems(lang).idOf(disk).isPresent(), "y sigue siendo nuestro: las mesas del juego no lo aceptan");
    }
}
