package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.store.ChestType;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class ChestMenuTest extends MachineMenuFixture {
    private final ItemStack[] mine = new ItemStack[36];
    private ItemStack cursor;
    private final List<Device> touched = new ArrayList<>();
    private final PlayerSaves saves = new PlayerSaves(() -> { }, mock(AuditLog.class), stacks::kind);
    private final List<ChestMenu> open = new ArrayList<>();
    private Consumer<String> asked;
    private ChestMenu menu;

    @BeforeEach void chest() {
        when(trust.trusted(any())).thenReturn(new java.util.concurrent.CompletableFuture<>());
        PlayerInventory inv = mock(PlayerInventory.class);
        when(inv.getStorageContents()).thenAnswer(i -> mine.clone());
        when(inv.getItem(anyInt())).thenAnswer(i -> mine[i.<Integer>getArgument(0)]);
        doAnswer(i -> mine[i.<Integer>getArgument(0)] = i.getArgument(1)).when(inv).setItem(anyInt(), any());
        when(player.getInventory()).thenReturn(inv);
        when(player.getName()).thenReturn("Sack");
        doAnswer(i -> cursor = i.getArgument(0)).when(player).setItemOnCursor(any());
        stacks.max = k -> k.equals("SHULKER_BOX") ? 1 : 64;
        put(new ChestType(TestBlocks.def("chest_iron", "{type: chest, tier: 1, slots: 90}"), () -> BlockLook.of("chest_iron"), stacks, touched::add));
        menu = show();
    }

    private ChestMenu show() {
        ChestMenu m = new ChestMenu(player, device, lang, index, trust, Runnable::run, (p, d) -> allowed,
                new ChestMenu.Tools(stacks, saves, (p, d, was, then) -> asked = then, stacks::kind, d -> open.forEach(ChestMenu::refresh)));
        m.open();
        open.add(m);
        return m;
    }

    private InventoryClickEvent at(int slot, ClickType type) { return click(menu, slot, type, cursor == null ? stacks.air() : cursor); }

    private String held() { return stacks.empty(cursor) ? "" : stacks.kind(cursor) + " x" + cursor.getAmount(); }

    /** Todo lo que hay, en el cofre, en el jugador y en el cursor. */
    private Map<String, Integer> all() {
        Map<String, Integer> out = new TreeMap<>();
        Consumer<ItemStack> add = s -> {
            if (!stacks.empty(s)) out.merge(stacks.kind(s), s.getAmount(), Integer::sum);
        };
        for (int i = 0; i < device.inventory.size(); i++) add.accept(device.inventory.get(i));
        for (ItemStack s : mine) add.accept(s);
        add.accept(cursor);
        return out;
    }

    @Test void clicksWorkAsInAChest() {
        fill(0, "STONE", 11);
        menu.refresh();
        at(0, ClickType.RIGHT);
        assertEquals("STONE x6", held());
        assertEquals("STONE x5", in(0));
        at(3, ClickType.RIGHT);
        assertEquals("STONE x1", in(3));
        at(0, ClickType.LEFT);
        assertEquals("STONE x10", in(0));
        assertEquals("", held());
        fill(1, "DIRT", 7);
        menu.refresh();
        at(1, ClickType.LEFT);
        at(0, ClickType.LEFT);
        assertEquals("DIRT x7", in(0));
        assertEquals("STONE x10", held());
        assertEquals(Map.of("STONE", 11, "DIRT", 7), all());
        assertEquals(List.of(device), touched.stream().distinct().toList());
        assertFalse(saves.saved(player));
    }

    @Test void aFullStackOnlyTakesWhatFits() {
        fill(0, "STONE", 60);
        menu.refresh();
        cursor = stacks.of("STONE", 10);
        at(0, ClickType.LEFT);
        assertEquals("STONE x64", in(0));
        assertEquals("STONE x6", held());
        at(0, ClickType.LEFT);
        assertEquals(Map.of("STONE", 70), all());
    }

    @Test void shiftMovesBothWaysAndReachesOtherPages() {
        fill(0, "STONE", 64);
        menu.refresh();
        for (int i = 1; i < 36; i++) mine[i] = stacks.of("DIRT", 64);
        mine[0] = stacks.of("STONE", 40);
        at(0, ClickType.SHIFT_LEFT);
        assertEquals("STONE x40", in(0), "solo lo que cabía");
        assertEquals(64, mine[0].getAmount());
        for (int i = 1; i < 45; i++) fill(i, "SAND", 64);
        menu.refresh();
        InventoryClickEvent e = shiftFromPlayer(menu, stacks.of("GRAVEL", 9));
        verify(e).setCurrentItem(null);
        assertEquals("GRAVEL x9", in(45));
    }

    @Test void aNumberSwapsWithTheHotbar() {
        fill(0, "STONE", 5);
        menu.refresh();
        mine[2] = stacks.of("DIRT", 3);
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getClick()).thenReturn(ClickType.NUMBER_KEY);
        when(e.getRawSlot()).thenReturn(0);
        when(e.getHotbarButton()).thenReturn(2);
        menu.handleClick(e);
        assertEquals("DIRT x3", in(0));
        assertEquals("STONE", stacks.kind(mine[2]));
        assertEquals(Map.of("STONE", 5, "DIRT", 3), all());
    }

    /** El juego ya hizo el reparto: aquí se apunta el lado del cofre. */
    @Test void aDragIsWrittenDownAndLetThrough() {
        fill(0, "STONE", 2);
        menu.refresh();
        InventoryDragEvent e = drag(Map.of(0, stacks.of("STONE", 7), 1, stacks.of("STONE", 5), 60, stacks.of("STONE", 5)));
        verify(e).setCancelled(false);
        assertEquals(List.of("STONE x7", "STONE x5"), List.of(in(0), in(1)));
        assertFalse(saves.saved(player));
        verify(drag(Map.of(1, stacks.of("STONE", 9), 46, stacks.of("STONE", 5))), never()).setCancelled(false);
        assertEquals("STONE x5", in(1), "tocaba un botón");
        fill(2, "DIRT", 1); // cambió y no lo ha visto
        verify(drag(Map.of(2, stacks.of("STONE", 9))), never()).setCancelled(false);
        assertEquals("DIRT x1", in(2));
        allowed = false;
        verify(drag(Map.of(5, stacks.of("STONE", 9))), never()).setCancelled(false);
        assertEquals("", in(5));
    }

    private InventoryDragEvent drag(Map<Integer, ItemStack> now) {
        InventoryDragEvent e = mock(InventoryDragEvent.class);
        when(e.getNewItems()).thenReturn(now);
        menu.handleDrag(e);
        return e;
    }

    @Test void aSlotThatChangedIsOnlyRedrawn() {
        fill(0, "STONE", 5);
        menu.refresh();
        device.inventory.extract(0, 5, false); // una tubería
        at(0, ClickType.LEFT);
        assertEquals("", held());
        assertTrue(stacks.empty(top[0]));
        fill(0, "DIRT", 2);
        cursor = stacks.of("STONE", 4);
        at(0, ClickType.LEFT);
        assertEquals("DIRT x2", in(0));
        assertEquals("STONE x4", held());
    }

    @Test void twoPlayersSeeEachOther() {
        fill(0, "STONE", 5);
        menu.refresh();
        ItemStack[] first = top;
        ChestMenu other = show();
        click(other, 0, ClickType.LEFT, stacks.air());
        assertTrue(stacks.empty(first[0]));
        assertTrue(stacks.empty(top[0]));
    }

    @Test void whatDoesNotStackGoesIn() {
        cursor = stacks.of("SHULKER_BOX", 1);
        at(0, ClickType.LEFT);
        assertEquals("SHULKER_BOX x1", in(0));
        assertEquals("", held());
    }

    @Test void pages() {
        fill(50, "STONE", 3);
        assertNull(top[ChestMenu.PREV] == null ? null : names.get(top[ChestMenu.PREV]));
        at(ChestMenu.NEXT, ClickType.LEFT);
        assertEquals("STONE", stacks.kind(top[5]));
        assertEquals("menu.chest.page page 2 pages 2", names.get(top[ChestMenu.INFO]));
        at(ChestMenu.NEXT, ClickType.LEFT);
        at(5, ClickType.LEFT);
        assertEquals("STONE x3", held());
        assertEquals("", in(50));
        at(ChestMenu.PREV, ClickType.LEFT);
        at(0, ClickType.LEFT);
        assertEquals("STONE x3", in(0));
    }

    @Test void sortingMergesAndLosesNothing() {
        fill(3, "STONE", 40);
        fill(70, "STONE", 40);
        fill(10, "DIRT", 1);
        fill(11, "STONE#named", 1);
        Map<String, Integer> before = all();
        at(ChestMenu.SORT, ClickType.LEFT);
        assertEquals(List.of("DIRT x1", "STONE x64", "STONE x16", "STONE#named x1", ""), List.of(in(0), in(1), in(2), in(3), in(4)));
        assertEquals(before, all());
        assertEquals(1, touched.size());
    }

    @Test void stowingKeepsTheHotbarAndTheRest() {
        fill(0, "STONE", 60);
        mine[0] = stacks.of("STONE", 5);
        mine[9] = stacks.of("STONE", 10);
        mine[10] = stacks.of("DIRT", 10);
        Map<String, Integer> before = all();
        at(ChestMenu.STOW, ClickType.LEFT);
        assertEquals(List.of("STONE x64", "STONE x6"), List.of(in(0), in(1)));
        assertNull(mine[9]);
        assertEquals(5, mine[0].getAmount());
        assertEquals(10, mine[10].getAmount());
        assertEquals(before, all());
    }

    @Test void searchingJumpsFromOneToTheNext() {
        fill(2, "STONE", 1);
        fill(50, "SANDSTONE", 1);
        at(ChestMenu.SEARCH, ClickType.LEFT);
        asked.accept("stone");
        assertEquals("menu.chest.found slot 3 page 1", lores.get(top[ChestMenu.SEARCH]).get(1));
        at(ChestMenu.SEARCH, ClickType.RIGHT);
        assertEquals("menu.chest.found slot 6 page 2", lores.get(top[ChestMenu.SEARCH]).get(1));
        assertEquals("SANDSTONE", stacks.kind(top[5]));
        at(ChestMenu.SEARCH, ClickType.RIGHT);
        assertEquals("STONE", stacks.kind(top[2]));
        asked.accept("oro");
        assertEquals("menu.chest.not_found", lores.get(top[ChestMenu.SEARCH]).get(1));
    }

    @Test void withoutAccessNothingMoves() {
        fill(0, "STONE", 5);
        menu.refresh();
        allowed = false;
        at(0, ClickType.LEFT);
        verify(shiftFromPlayer(menu, stacks.of("STONE", 9)), never()).setCurrentItem(any());
        assertEquals("STONE x5", in(0));
        verify(player, atLeastOnce()).closeInventory();
    }

    @Test void otherClicksDoNothing() {
        fill(0, "STONE", 5);
        menu.refresh();
        for (ClickType c : List.of(ClickType.DOUBLE_CLICK, ClickType.DROP, ClickType.CONTROL_DROP, ClickType.MIDDLE, ClickType.SWAP_OFFHAND)) at(0, c);
        assertEquals(Map.of("STONE", 5), all());
        ownInventoryKeepsSimpleClicks(menu);
    }
}
