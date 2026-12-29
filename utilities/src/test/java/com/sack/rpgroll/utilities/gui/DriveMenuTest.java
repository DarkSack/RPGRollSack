package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.disk.DiskFixture;
import com.sack.rpgroll.utilities.disk.DriveClicks;
import com.sack.rpgroll.utilities.disk.DriveType;
import com.sack.rpgroll.utilities.pipe.PipeRoutes.Priority;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import com.sack.rpgroll.utilities.store.StorePriority;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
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
import static org.mockito.Mockito.*;

class DriveMenuTest extends MachineMenuFixture {
    private final List<Device> picked = new ArrayList<>();
    private final ItemStack[] mine = new ItemStack[36];
    private DiskFixture f;
    private DriveType type;
    private DriveMenu menu;
    private int filters;

    @BeforeEach void drive() {
        when(trust.trusted(any())).thenReturn(new java.util.concurrent.CompletableFuture<>());
        PlayerInventory inv = mock(PlayerInventory.class);
        when(inv.getStorageContents()).thenAnswer(i -> mine.clone());
        when(inv.getItem(anyInt())).thenAnswer(i -> mine[i.<Integer>getArgument(0)]);
        doAnswer(i -> mine[i.<Integer>getArgument(0)] = i.getArgument(1)).when(inv).setItem(anyInt(), any());
        when(player.getInventory()).thenReturn(inv);
        when(player.isConnected()).thenReturn(true);
        f = new DiskFixture(stacks, d -> { });
        type = f.type;
        put(type);
        device.inventory.set(0, f.disk("disk_1k"));
        device.inventory.set(1, f.disk("disk_1k"));
        f.charge(device);
        type.arrived(device);
        type.tick(device, 1);
        type.insert(device, stacks.of("STONE", 9), false);
        menu = open(type);
    }

    private DriveMenu open(DriveType t) {
        DriveClicks clicks = new DriveClicks(f.store, f.items, stacks, new PlayerSaves(() -> { }, mock(AuditLog.class), stacks::kind), mock(AuditLog.class), d -> true);
        DriveMenu m = new DriveMenu(player, device, lang, index, trust, Runnable::run, (p, d) -> allowed,
                new DriveMenu.Tools(clicks, f.items, (x, back) -> filters++, (p, d) -> picked.add(d)));
        m.open();
        return m;
    }

    private void left(int slot) { click(menu, slot, ClickType.LEFT, stacks.air()); }

    private void ownClick(int slot, ClickType c) {
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getClick()).thenReturn(c);
        when(e.getSlot()).thenReturn(slot);
        menu.handlePlayerInventoryClick(e);
    }

    @Test void itShowsItsDisksAndTheTotal() {
        assertEquals(List.of("menu.drive.take_hint", "menu.drive.pour_hint"), lores.get(top[DriveMenu.DISKS[0]]));
        assertEquals(List.of("item.disk.bytes used 0 bytes 1,024", "menu.drive.take_hint"), lores.get(top[DriveMenu.DISKS[1]]));
        assertEquals("menu.drive.empty", names.get(top[DriveMenu.DISKS[2]]));
        assertEquals(List.of("item.disk.bytes used 10 bytes 2,048"), lores.get(top[DriveMenu.TOTAL]));
    }

    @Test void itSaysHowItIs() {
        assertEquals("menu.drive.running", names.get(top[DriveMenu.STATE]));
        assertTrue(lores.get(top[DriveMenu.STATE]).contains("menu.drive.cost cost 12"));
        EnergySpec.setStored(device, 0);
        type.tick(device, 20);
        menu.refreshEnergy();
        assertEquals("menu.drive.no_energy", names.get(top[DriveMenu.STATE]));
        f.store.unload(device.id);
        menu.refreshEnergy();
        assertEquals("menu.drive.loading", names.get(top[DriveMenu.STATE]));
    }

    @Test void aClickPutsAndTakesThem() {
        mine[4] = f.disk("disk_16k");
        ownClick(4, ClickType.LEFT);
        assertEquals("disk_16k", type.kind(device, 2));
        ownClick(5, ClickType.LEFT);
        for (ClickType c : List.of(ClickType.NUMBER_KEY, ClickType.DROP, ClickType.DOUBLE_CLICK)) click(menu, DriveMenu.DISKS[2], c, stacks.air());
        assertEquals("disk_16k", type.kind(device, 2));
        left(DriveMenu.DISKS[2]);
        assertNull(type.kind(device, 2));
        assertEquals("PAPER#disk_16k", stacks.kind(mine[0]));
        left(DriveMenu.DISKS[7]);
        assertEquals("menu.drive.empty", names.get(top[DriveMenu.DISKS[2]]));
    }

    @Test void shiftClickPoursOneIntoTheOthers() {
        click(menu, DriveMenu.DISKS[0], ClickType.SHIFT_LEFT, stacks.air());
        assertTrue(type.disk(device, 0).isEmpty());
        assertEquals(Map.of("STONE", 9L), f.all(device));
        assertEquals(9, type.disk(device, 1).orElseThrow().amount(0));
        assertTrue(java.util.Arrays.stream(mine).allMatch(stacks::empty), "no lo saca");
        verify(lang).send(player, "menu.drive.poured", "count", "9");
        f.store.unload(device.id);
        click(menu, DriveMenu.DISKS[1], ClickType.SHIFT_LEFT, stacks.air());
        verify(lang).send(player, "menu.drive.poured_nothing");
    }

    @Test void itsOtherButtons() {
        assertEquals(Priority.LOW, StorePriority.of(device));
        left(DriveMenu.PRIORITY);
        assertEquals(Priority.NORMAL, StorePriority.of(device));
        left(DriveMenu.FILTER);
        assertEquals(1, filters);
        left(DriveMenu.PICK);
        assertEquals(List.of(device), picked);
        verify(player).closeInventory();
    }

    @Test void withoutAccessTheNextClickClosesIt() {
        allowed = false;
        mine[4] = f.disk("disk_16k");
        ownClick(4, ClickType.LEFT);
        left(DriveMenu.DISKS[0]);
        left(DriveMenu.PICK);
        assertNull(type.kind(device, 2));
        assertEquals("disk_1k", type.kind(device, 0));
        assertTrue(picked.isEmpty());
        verify(player, atLeastOnce()).closeInventory();
    }
}
