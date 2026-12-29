package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import com.sack.rpgroll.utilities.store.TrashLog;
import com.sack.rpgroll.utilities.store.TrashType;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Las tres papeleras y su menú. */
class TrashMenuTest extends MachineMenuFixture {
    private final AuditLog audit = mock(AuditLog.class);
    private final TrashLog log = new TrashLog(audit, stacks::kind);
    private final List<Device> touched = new ArrayList<>();
    private final PlayerSaves saves = new PlayerSaves(() -> { }, mock(AuditLog.class), stacks::kind);
    private final ItemStack[] mine = new ItemStack[36];
    private TrashType type;
    private TrashMenu menu;

    @BeforeEach void pockets() {
        when(trust.trusted(any())).thenReturn(new java.util.concurrent.CompletableFuture<>());
        PlayerInventory inv = mock(PlayerInventory.class);
        when(inv.getStorageContents()).thenAnswer(i -> mine.clone());
        doAnswer(i -> mine[i.<Integer>getArgument(0)] = i.getArgument(1)).when(inv).setItem(anyInt(), any());
        when(player.getInventory()).thenReturn(inv);
        when(player.getName()).thenReturn("Sack");
    }

    private void trash(String yaml) {
        type = new TrashType(TestBlocks.def("trash", "{type: trash, tier: 1, " + yaml + "}"), () -> BlockLook.of("trash"), () -> fluids, () -> items, stacks, log, touched::add);
        put(type);
        menu = new TrashMenu(player, device, lang, index, trust, Runnable::run, (p, d) -> allowed, new TrashMenu.Tools(stacks, saves, () -> items, fluidIcons, log));
        menu.open();
    }

    private void left(int slot, ItemStack cursor) { click(menu, slot, ClickType.LEFT, cursor); }

    @Test void withoutMarksItTakesNothing() {
        trash("of: item");
        assertEquals(0, type.burn(device, stacks.of("COBBLESTONE", 64)));
        assertEquals(0, device.inventory.insert(stacks.of("COBBLESTONE", 64), false), "una máquina pegada, nunca");
        type.tick(device, 10);
        assertEquals(DeviceState.OFF, device.state);
    }

    @Test void onlyTheMarkedAndWithItsSameData() {
        trash("of: item");
        left(TrashMenu.MARKS + 2, stacks.of("IRON_INGOT", 5));
        assertEquals(64, type.burn(device, stacks.of("IRON_INGOT", 64)));
        assertEquals(0, type.burn(device, stacks.of("IRON_INGOT#named", 64)));
        assertEquals(0, type.burn(device, stacks.of("GOLD_INGOT", 64)));
        type.tick(device, 10);
        assertEquals(DeviceState.ON, device.state);
        assertEquals(0, device.inventory.insert(stacks.of("IRON_INGOT", 64), false), "por la red, no pegada");
        left(TrashMenu.MARKS + 2, stacks.air());
        assertEquals(0, type.burn(device, stacks.of("IRON_INGOT", 64)));
    }

    @Test void whatTheNetworkBringsIsWrittenDownOnceAMinute() {
        trash("of: item");
        left(TrashMenu.MARKS, stacks.of("IRON_INGOT", 1));
        for (int i = 0; i < 3; i++) type.burn(device, stacks.of("IRON_INGOT", 10));
        verifyNoInteractions(audit);
        log.minute();
        log.minute();
        verify(audit, times(1)).record("-", "trash.network", device.id.toString(), "30 IRON_INGOT");
        verifyNoMoreInteractions(audit);
    }

    @Test void whatIsPutByHandStaysUntilErased() {
        trash("of: item");
        left(0, stacks.of("DIRT", 10));
        verify(shiftFromPlayer(menu, stacks.of("STONE", 7))).setCurrentItem(null);
        InventoryDragEvent e = mock(InventoryDragEvent.class);
        Map<Integer, ItemStack> four = Map.of(2, stacks.of("DIRT", 4));
        when(e.getNewItems()).thenReturn(four);
        menu.handleDrag(e);
        verify(e).setCancelled(false);
        assertEquals(List.of("DIRT x10", "STONE x7", "DIRT x4"), List.of(in(0), in(1), in(2)));
        type.tick(device, 10);
        Device again = Device.fromRow(device.toRow(), type, stacks);
        assertEquals(14, again.inventory.count(stacks.of("DIRT", 1), TrashType.SLOTS));
        click(menu, 1, ClickType.SHIFT_LEFT, stacks.air());
        assertEquals("STONE", stacks.kind(mine[0]), "un error se deshace");
        verifyNoInteractions(audit);
        left(TrashMenu.ERASE, stacks.air());
        assertEquals("", in(0) + in(1) + in(2));
        verify(audit).record("Sack", "trash.erase", device.id.toString(), "14 DIRT");
        left(TrashMenu.ERASE, stacks.air());
        verify(audit, times(1)).record(any(), any(), any(), any());
        assertFalse(touched.isEmpty());
        assertFalse(saves.saved(player));
    }

    @Test void theFluidOneOnlyTakesTheChosen() {
        trash("of: fluid, rate: 100");
        assertEquals(0, device.fluids.fill("water", 500, false));
        assertEquals("menu.trash.no_fluid", names.get(top[TrashMenu.CHOICE]));
        assertTrue(type.usesFluid(device, "lava") && type.usesFluid(device, "water"));
        left(TrashMenu.CHOICE, stacks.air());
        String chosen = type.fluid(device);
        assertNotNull(chosen);
        for (String f : fluids.fluids().keySet()) assertEquals(f.equals(chosen) ? 1_000 : 0, device.fluids.fill(f, 5_000, false), f);
        type.tick(device, 10);
        assertEquals(0, device.fluids.amount(0));
        log.minute();
        verify(audit).record("-", "trash.network", device.id.toString(), "1000 " + chosen);
        click(menu, TrashMenu.CHOICE, ClickType.RIGHT, stacks.air());
        assertNull(type.fluid(device));
    }

    @Test void theEnergyOneComesOff() {
        trash("of: energy, rate: 100");
        assertFalse(TrashType.burns(device));
        left(TrashMenu.CHOICE, stacks.air());
        assertTrue(TrashType.burns(device));
        assertEquals("menu.trash.on", names.get(top[TrashMenu.CHOICE]));
        left(TrashMenu.CHOICE, stacks.air());
        assertFalse(TrashType.burns(device));
    }

    @Test void withoutAccessNothingIsErasedNorMarked() {
        trash("of: item");
        left(0, stacks.of("DIRT", 10));
        allowed = false;
        left(TrashMenu.ERASE, stacks.air());
        left(TrashMenu.MARKS, stacks.of("STONE", 1));
        assertEquals("DIRT x10", in(0));
        assertFalse(type.marked(device, stacks.of("STONE", 1)));
        verify(audit, never()).record(anyString(), eq("trash.erase"), any(), any());
    }
}
