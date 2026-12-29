package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.pipe.PipeRoutes.Priority;
import com.sack.rpgroll.utilities.store.DrawerType;
import com.sack.rpgroll.utilities.store.StorePriority;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DrawerMenuTest extends MachineMenuFixture {
    private final List<Device> picked = new ArrayList<>();
    private DrawerMenu menu;

    @BeforeEach void drawer() {
        when(trust.trusted(any())).thenReturn(new java.util.concurrent.CompletableFuture<>());
        put(new DrawerType(TestBlocks.def("cajon", "{type: drawer, tier: 1, bins: 1, capacity: 2048}"), () -> BlockLook.of("cajon"), stacks, null, d -> { }));
        device.bins.add(0, stacks.of("STONE", 1), 1240, false);
        menu = new DrawerMenu(player, device, lang, index, trust, Runnable::run, (p, d) -> allowed, stacks, (p, d) -> picked.add(d));
        menu.open();
    }

    private void left(int slot) { click(menu, slot, ClickType.LEFT, stacks.air()); }

    @Test void itShowsWhatItHolds() {
        assertEquals("STONE", stacks.kind(top[DrawerMenu.FIRST]));
        assertEquals(List.of("menu.drawer.amount count 1,240 max 2,048"), lores.get(top[DrawerMenu.FIRST]));
    }

    @Test void itsOptionsChangeWithAClick() {
        left(DrawerMenu.LOCK);
        assertTrue(DrawerType.locked(device));
        left(DrawerMenu.VOID);
        assertTrue(DrawerType.voids(device));
        assertEquals(Priority.LOW, StorePriority.of(device));
        left(DrawerMenu.PRIORITY);
        assertEquals(Priority.NORMAL, StorePriority.of(device));
        left(DrawerMenu.PRIORITY);
        assertEquals(Priority.HIGH, StorePriority.of(device));
        left(DrawerMenu.PRIORITY);
        assertEquals(Priority.LOW, StorePriority.of(device));
        left(DrawerMenu.LOCK);
        left(DrawerMenu.VOID);
        assertFalse(DrawerType.locked(device) || DrawerType.voids(device));
    }

    @Test void nothingIsTakenFromTheMenu() {
        for (ClickType c : ClickType.values()) click(menu, DrawerMenu.FIRST, c, stacks.air());
        assertEquals(1240, device.bins.amount(0));
    }

    @Test void pickingItUpAsksWhoeverBreaksIt() {
        left(DrawerMenu.PICK);
        assertEquals(List.of(device), picked);
        verify(player).closeInventory();
    }

    @Test void withoutAccessTheNextClickClosesIt() {
        allowed = false;
        left(DrawerMenu.LOCK);
        left(DrawerMenu.PICK);
        assertFalse(DrawerType.locked(device));
        assertTrue(picked.isEmpty());
        verify(player, atLeastOnce()).closeInventory();
    }
}
