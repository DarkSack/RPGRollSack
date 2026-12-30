package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.index.FarChests.Far;
import com.sack.rpgroll.utilities.index.Deposit;
import com.sack.rpgroll.utilities.index.FarFetch;
import com.sack.rpgroll.utilities.index.TerminalAccess;
import com.sack.rpgroll.utilities.index.Session;
import com.sack.rpgroll.utilities.index.Stock;
import com.sack.rpgroll.utilities.index.Withdraw;
import com.sack.rpgroll.utilities.index.Withdraw.Result;
import com.sack.rpgroll.utilities.index.Withdraw.Why;
import com.sack.rpgroll.utilities.pipe.IndexerType;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class IndexerMenuTest extends MachineMenuFixture {
    private static final int PREV = 45;
    private static final int CHESTS = 47;
    private static final int STORE = 48;
    private static final int SEARCH = 49;
    private static final int ORDER = 50;
    private static final int ACCESS = 51;
    private static final int NEXT = 53;

    private final Stock stock = new Stock(stacks, stacks::kind, stacks::kind);
    private final Session session = mock(Session.class);
    private final Withdraw withdraw = mock(Withdraw.class);
    private final FarFetch fetch = mock(FarFetch.class);
    private final IndexerMenu.Ask ask = mock(IndexerMenu.Ask.class);
    private final IndexerMenus menus = new IndexerMenus();
    private final Deposit deposit = mock(Deposit.class);
    private final IndexerMenu.Tools tools = new IndexerMenu.Tools((p, d) -> session, withdraw, deposit, fetch, stacks, ask, menus,
            new TerminalAccess((p, d) -> allowed, (p, at) -> true, index), new PeopleMenu.Tools((p, title, icon, current, then) -> { }, name -> null), null);
    private static final IndexerType TERMINAL = new IndexerType(TestBlocks.def("terminal_storage", "{type: terminal, tier: 3}"), () -> BlockLook.of("terminal_storage"));
    private final IndexerType type = new IndexerType(TestBlocks.def("indexer", "{type: indexer, tier: 4}"), () -> BlockLook.of("indexer"));

    private static BlockPos at(int x) { return new BlockPos("w", x, 70, 9); }

    @BeforeEach void reading() {
        when(player.isConnected()).thenReturn(true);
        when(trust.trusted(any())).thenReturn(new java.util.concurrent.CompletableFuture<>());
        when(session.stock()).thenReturn(stock);
        when(session.complete()).thenReturn(true);
        when(session.chests()).thenReturn(List.of(at(1), at(2)));
        when(withdraw.take(any(), any(), any(), any(), anyInt())).thenReturn(new Result(1, Why.OK));
        put(type);
    }

    private IndexerMenu show() {
        IndexerMenu m = new IndexerMenu(player, device, lang, index, trust, Runnable::run, tools);
        m.open();
        return m;
    }

    private void click(IndexerMenu m, int slot, ClickType type) { click(m, slot, type, stacks.air()); }

    private String kind(int slot) { return top[slot] == null ? null : stacks.kind(top[slot]); }

    private void fill(BlockPos p, int kinds) {
        List<ItemStack> all = new ArrayList<>();
        for (int i = 0; i < kinds; i++) all.add(stacks.of("STONE#" + (char) ('A' + i / 26) + (char) ('A' + i % 26), 100 - i));
        stock.put(p, all, false);
    }

    /** Lo que se le diera mientras está muerto se perdería al reaparecer. */
    @Test void theDeadGetNothingFromFar() {
        assertTrue(IndexerMenu.usable(player, device, index, (p, d) -> true));
        when(player.isDead()).thenReturn(true);
        assertFalse(IndexerMenu.usable(player, device, index, (p, d) -> true));
    }

    @Test void whatThereIsAndHowMuch() {
        stock.put(at(1), List.of(stacks.of("STONE", 640), stacks.of("DIRT", 5)), false);
        stock.put(at(2), List.of(stacks.of("STONE", 600)), true);
        when(session.seenAt(any(ItemStack.class))).thenReturn(System.currentTimeMillis() - 5 * 60_000 - 1_000);
        show();
        assertEquals(List.of("STONE", "DIRT"), List.of(kind(0), kind(1)));
        assertEquals(List.of(64, 5), List.of(top[0].getAmount(), top[1].getAmount()));
        assertEquals(List.of("menu.indexer.total count 1.240", "menu.indexer.in count 2", "menu.indexer.far count 600 ago menu.indexer.ago.minutes count 5", "menu.indexer.take_hint", "menu.indexer.take_more"),
                lores.get(top[0]).stream().map(s -> s.replace(',', '.')).toList());
        assertFalse(lores.get(top[1]).stream().anyMatch(s -> s.startsWith("menu.indexer.far")));
        assertNull(top[2]);
    }

    @Test void eachClickAsksForItsAmount() {
        stock.put(at(1), List.of(stacks.of("STONE", 640)), false);
        stock.put(at(2), List.of(stacks.of("STONE", 6)), false);
        IndexerMenu m = show();
        ItemStack stone = stock.lines("", Stock.Order.AMOUNT).getFirst().item();
        click(m, 0, ClickType.LEFT);
        verify(withdraw).take(player, device, List.of(at(2), at(1)), stone, 64);
        click(m, 0, ClickType.RIGHT);
        verify(withdraw).take(player, device, List.of(at(2), at(1)), stone, 1);
        click(m, 0, ClickType.SHIFT_LEFT);
        verify(withdraw).take(player, device, List.of(at(2), at(1)), stone, Integer.MAX_VALUE);
        for (ClickType t : List.of(ClickType.DOUBLE_CLICK, ClickType.DROP, ClickType.CONTROL_DROP, ClickType.NUMBER_KEY, ClickType.SWAP_OFFHAND,
                ClickType.MIDDLE, ClickType.CREATIVE)) click(m, 0, t);
        click(m, 1, ClickType.LEFT);
        click(m, -999, ClickType.LEFT);
        click(m, 46, ClickType.LEFT);
        verifyNoMoreInteractions(withdraw);
    }

    /** Se vuelve a leer solo de donde pudo salir. */
    @Test void whatWasTakenIsReadAgainAndTheReasonIsSaid() {
        stock.put(at(1), List.of(stacks.of("STONE", 640)), false);
        stock.put(at(2), List.of(stacks.of("STONE", 6)), false);
        IndexerMenu m = show();
        when(withdraw.take(any(), any(), any(), any(), anyInt())).thenReturn(new Result(5, Why.OK));
        click(m, 0, ClickType.LEFT);
        verify(session).reread(List.of(at(2)));
        when(withdraw.take(any(), any(), any(), any(), anyInt())).thenReturn(new Result(64, Why.OK));
        click(m, 0, ClickType.LEFT);
        verify(session).reread(List.of(at(2), at(1)));
        verify(lang, never()).send(any(), any());
        when(withdraw.take(any(), any(), any(), any(), anyInt())).thenReturn(new Result(0, Why.FULL));
        click(m, 0, ClickType.LEFT);
        verify(lang).send(player, "menu.indexer.why.full");
    }

    /** De los lejanos, solo lo que falte; mientras tanto se dice que se está trayendo. */
    @Test void whatIsMissingComesFromFar() {
        stock.put(at(1), List.of(stacks.of("STONE", 10)), false);
        stock.put(at(2), List.of(stacks.of("STONE", 90)), true);
        List<Far> far = List.of(new Far(at(2), List.of(at(2).chunk()), 5));
        when(session.far(any())).thenReturn(far);
        IndexerMenu m = show();
        when(withdraw.take(any(), any(), any(), any(), anyInt())).thenReturn(new Result(1, Why.OK));
        click(m, 0, ClickType.RIGHT);
        verifyNoInteractions(fetch);
        when(withdraw.take(any(), any(), any(), any(), anyInt())).thenReturn(new Result(10, Why.OK));
        click(m, 0, ClickType.LEFT);
        @SuppressWarnings("unchecked") org.mockito.ArgumentCaptor<Consumer<FarFetch.Result>> done = org.mockito.ArgumentCaptor.forClass(Consumer.class);
        verify(fetch).fetch(eq(player), eq(device), eq(far), any(), eq(54), done.capture());
        assertEquals("menu.indexer.fetching", names.get(top[CHESTS]));
        when(withdraw.take(any(), any(), any(), any(), anyInt())).thenReturn(new Result(0, Why.GONE));
        click(m, 0, ClickType.SHIFT_LEFT);
        verify(lang).send(player, "menu.indexer.why.busy");
        verifyNoMoreInteractions(fetch);
        done.getValue().accept(new FarFetch.Result(3, FarFetch.Why.CUT));
        verify(lang).send(player, "menu.indexer.why.cut");
        verify(session).refresh();
        assertEquals("menu.indexer.chests count 2", names.get(top[CHESTS]));
        when(withdraw.take(any(), any(), any(), any(), anyInt())).thenReturn(new Result(0, Why.FULL));
        click(m, 0, ClickType.LEFT);
        verify(lang).send(player, "menu.indexer.why.full");
        verifyNoMoreInteractions(fetch);
        when(withdraw.take(any(), any(), any(), any(), anyInt())).thenReturn(new Result(0, Why.GONE));
        click(m, 0, ClickType.SHIFT_LEFT);
        verify(fetch).fetch(eq(player), eq(device), eq(far), any(), eq(Integer.MAX_VALUE), any());
    }

    /** Su chunk se estaba yendo justo entonces: se repite solo, y sale de los lejanos en cuanto se sabe que lo es. */
    @Test void aClickWhileItsChunkLeavesIsRepeated() {
        stock.put(at(1), List.of(stacks.of("STONE", 640)), false);
        IndexerMenu m = show();
        when(withdraw.take(any(), any(), any(), any(), anyInt())).thenReturn(new Result(0, Why.WAITING));
        click(m, 0, ClickType.LEFT);
        assertEquals("menu.indexer.fetching", names.get(top[CHESTS]));
        when(withdraw.take(any(), any(), any(), any(), anyInt())).thenReturn(new Result(0, Why.GONE));
        menus.tick(10, 1_000);
        List<Far> far = List.of(new Far(at(1), List.of(at(1).chunk()), 5));
        when(session.far(any())).thenReturn(far);
        menus.tick(10, 1_000);
        menus.tick(10, 1_000);
        verify(fetch, times(1)).fetch(eq(player), eq(device), eq(far), any(), eq(64), any());
        verify(lang, never()).send(any(), any());
    }

    @Test void itStopsRepeatingAndSaysIt() {
        stock.put(at(1), List.of(stacks.of("STONE", 640)), false);
        IndexerMenu m = show();
        when(withdraw.take(any(), any(), any(), any(), anyInt())).thenReturn(new Result(0, Why.WAITING));
        click(m, 0, ClickType.LEFT);
        for (int i = 0; i < 30; i++) menus.tick(10, 1_000);
        verify(lang, times(1)).send(player, "menu.indexer.why.waiting");
        when(withdraw.take(any(), any(), any(), any(), anyInt())).thenReturn(new Result(64, Why.OK));
        menus.tick(10, 1_000);
        verify(withdraw, atMost(22)).take(any(), any(), any(), any(), anyInt());
        assertEquals("menu.indexer.chests count 2", names.get(top[CHESTS]));
    }

    @Test void everyReasonHasItsText() {
        for (String l : List.of("es", "en", "pt_BR")) {
            var y = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.File("src/main/resources/lang/" + l + ".yml"));
            for (FarFetch.Why w : FarFetch.Why.values()) if (w != FarFetch.Why.OK) assertTrue(y.isString("menu.indexer.why." + w.name().toLowerCase()), l + " " + w);
            for (Why w : Why.values()) if (w != Why.OK) assertTrue(y.isString("menu.indexer.why." + w.name().toLowerCase()), l + " " + w);
        }
    }

    private InventoryClickEvent mine(IndexerMenu m, int slot, ClickType type) {
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getClick()).thenReturn(type);
        when(e.getSlot()).thenReturn(slot);
        m.handlePlayerInventoryClick(e);
        return e;
    }

    @Test void aTerminalStoresWhatIsClicked() {
        put(TERMINAL);
        IndexerMenu m = show();
        when(deposit.put(any(), any(), anyInt(), anyInt(), any())).thenReturn(new Deposit.Result(64, 0, Deposit.Why.OK, List.of(at(2))));
        verify(mine(m, 12, ClickType.LEFT)).setCancelled(true);
        verify(deposit).put(eq(player), eq(device), eq(12), eq(Integer.MAX_VALUE), any());
        verify(session).reread(List.of(at(2)));
        mine(m, 12, ClickType.RIGHT);
        verify(deposit).put(eq(player), eq(device), eq(12), eq(1), any());
        for (ClickType t : List.of(ClickType.SHIFT_LEFT, ClickType.SHIFT_RIGHT, ClickType.DOUBLE_CLICK, ClickType.DROP, ClickType.NUMBER_KEY)) mine(m, 12, t);
        verifyNoMoreInteractions(deposit);
        verify(lang, never()).send(any(), any());
        when(deposit.all(any(), any(), any())).thenReturn(new Deposit.Result(10, 7, Deposit.Why.FULL, List.of()));
        assertEquals("menu.terminal.store", names.get(top[STORE]));
        click(m, STORE, ClickType.LEFT);
        verify(lang).send(player, "menu.terminal.why.full", "count", 7);
        allowed = false;
        mine(m, 12, ClickType.LEFT);
        verify(deposit, times(2)).put(any(), any(), anyInt(), anyInt(), any());
        verify(lang).send(player, "menu.device.gone");
    }

    @Test void anIndexerHasNoneOfThat() {
        IndexerMenu m = show();
        assertNull(names.get(top[STORE]));
        click(m, STORE, ClickType.LEFT);
        mine(m, 12, ClickType.LEFT);
        verifyNoInteractions(deposit);
    }

    /** Lo que la lista no le deja no se ofrece, y se mira en cada clic. */
    @Test void theListHidesWhatTheyCannotDo() {
        put(TERMINAL);
        java.util.UUID owner = java.util.UUID.randomUUID();
        device = new com.sack.rpgroll.utilities.device.Device(device.id, TERMINAL, device.pos, owner, "PUBLIC", com.sack.rpgroll.utilities.api.DeviceState.OFF, new java.util.HashMap<>(),
                new com.sack.rpgroll.utilities.device.DeviceInventory(0, stacks));
        index.remove(device.id);
        index.put(device);
        when(player.hasPermission("rpgutilities.machine.use")).thenReturn(true);
        stock.put(at(1), List.of(stacks.of("STONE", 640)), false);
        TerminalAccess.set(device, player.getUniqueId(), java.util.EnumSet.of(TerminalAccess.Right.SEE));
        IndexerMenu m = show();
        assertNull(names.get(top[STORE]));
        assertFalse(lores.get(top[0]).contains("menu.indexer.take_hint"));
        click(m, STORE, ClickType.LEFT);
        verifyNoInteractions(deposit);
        TerminalAccess.set(device, player.getUniqueId(), java.util.EnumSet.noneOf(TerminalAccess.Right.class));
        menus.tick(10, 1_000);
        verify(lang).send(player, "menu.device.gone");
    }

    @Test void howManyDrivesAreDark() {
        when(session.dark()).thenReturn(2);
        show();
        assertTrue(lores.get(top[CHESTS]).contains("menu.terminal.dark count 2"));
    }

    /** Con la inalámbrica: ni acceso ni distancia al bloque; al salir del alcance se cierra. */
    @Test void fromAfar() {
        put(TERMINAL);
        location = new org.bukkit.Location(null, 900, 2, 3);
        String[] why = {null};
        IndexerMenu m = new IndexerMenu(player, device, lang, index, trust, Runnable::run, tools, true, p -> why[0]);
        m.open();
        assertNull(names.get(top[ACCESS]));
        click(m, ACCESS, ClickType.LEFT);
        assertSame(m, GUIListener.getActiveGUI(player));
        menus.tick(10, 1_000);
        verify(player, never()).closeInventory();
        why[0] = "device.wireless.far";
        mine(m, 12, ClickType.LEFT);
        verifyNoInteractions(deposit);
        verify(lang).send(player, "device.wireless.far");
        m.open();
        menus.tick(10, 1_000);
        verify(lang, times(2)).send(player, "device.wireless.far");
    }

    @Test void pagesOfFortyFive() {
        fill(at(1), 100);
        IndexerMenu m = show();
        assertEquals("STONE#AA", kind(0));
        assertEquals("STONE#BS", kind(44));
        assertNull(names.get(top[PREV]));
        click(m, PREV, ClickType.LEFT);
        assertEquals("STONE#AA", kind(0));
        click(m, NEXT, ClickType.LEFT);
        assertEquals("STONE#BT", kind(0));
        click(m, NEXT, ClickType.LEFT);
        assertEquals("STONE#DV", kind(9));
        assertNull(top[10]);
        assertNull(names.get(top[NEXT]));
        click(m, NEXT, ClickType.LEFT);
        assertEquals("STONE#DM", kind(0));
        stock.forget(at(1));                       // se vació entre dibujarlo y volver a leerlo
        m.build();
        assertNull(top[0]);
    }

    @Test void orderAndSearch() {
        stock.put(at(1), List.of(stacks.of("STONE", 9), stacks.of("DIRT", 5), stacks.of("SAND", 7)), false);
        IndexerMenu m = show();
        click(m, ORDER, ClickType.LEFT);
        assertEquals(List.of("DIRT", "SAND", "STONE"), List.of(kind(0), kind(1), kind(2)));
        assertEquals("menu.indexer.by_name", names.get(top[ORDER]));
        click(m, ORDER, ClickType.LEFT);
        assertEquals("STONE", kind(0));
        click(m, SEARCH, ClickType.LEFT);
        @SuppressWarnings("unchecked") org.mockito.ArgumentCaptor<Consumer<String>> then = org.mockito.ArgumentCaptor.forClass(Consumer.class);
        verify(ask).search(eq(player), eq(device), eq(""), then.capture());
        then.getValue().accept(" sánd ");
        verify(player, never()).closeInventory();
        verify(player, times(1)).openInventory(any(org.bukkit.inventory.Inventory.class));
        assertEquals("SAND", kind(0));
        assertNull(top[1]);
        assertTrue(lores.get(top[SEARCH]).contains("menu.table.search_current query sánd"));
        click(m, SEARCH, ClickType.LEFT);
        verify(ask).search(eq(player), eq(device), eq("sánd"), any());
        click(m, SEARCH, ClickType.RIGHT);
        assertEquals("STONE", kind(0));
    }

    /** Si el menú se cerró con la caja abierta, buscar lo vuelve a abrir; si ya no puede usarlo, no. */
    @Test void searchingBringsItBack() {
        stock.put(at(1), List.of(stacks.of("STONE", 9), stacks.of("SAND", 7)), false);
        IndexerMenu m = show();
        click(m, SEARCH, ClickType.LEFT);
        @SuppressWarnings("unchecked") org.mockito.ArgumentCaptor<Consumer<String>> then = org.mockito.ArgumentCaptor.forClass(Consumer.class);
        verify(ask).search(any(), any(), any(), then.capture());
        GUIListener.unregisterGUI(player);
        then.getValue().accept("sand");
        assertSame(m, GUIListener.getActiveGUI(player));
        assertEquals("SAND", kind(0));
        GUIListener.unregisterGUI(player);
        allowed = false;
        then.getValue().accept("");
        assertNull(GUIListener.getActiveGUI(player));
    }

    /** Los lejanos llegan de la base un poco después de abrir. */
    @Test void theFarOnesAppearWhenTheyArrive() {
        show();
        when(session.farChests()).thenReturn(1);
        when(session.seenAt(any(BlockPos.class))).thenReturn(System.currentTimeMillis() - 3 * 3_600_000L - 1_000);
        stock.put(at(2), List.of(stacks.of("SAND", 7)), true);
        menus.tick(1, 2_000);
        assertNull(kind(0));
        when(session.arrived()).thenReturn(true, false);
        menus.tick(1, 2_000);
        assertEquals("SAND", kind(0));
        assertTrue(lores.get(top[CHESTS]).contains("menu.indexer.far_chests count 1"));
        click((IndexerMenu) GUIListener.getActiveGUI(player), CHESTS, ClickType.LEFT);
        assertEquals(List.of("menu.indexer.is_loaded"), lores.get(top[0]));
        assertEquals(List.of("menu.indexer.is_far ago menu.indexer.ago.hours count 3"), lores.get(top[1]));
    }

    @Test void itSaysItIsReading() {
        when(session.complete()).thenReturn(false);
        when(session.read()).thenReturn(12);
        when(session.total()).thenReturn(40);
        IndexerMenu m = show();
        assertEquals("menu.indexer.reading read 12 total 40", names.get(top[CHESTS]));
        when(session.step(anyLong())).thenReturn(true);
        when(session.complete()).thenReturn(true);
        when(session.left()).thenReturn(3);
        menus.tick(1, 2_000);
        assertEquals("menu.indexer.chests count 2", names.get(top[CHESTS]));
        assertTrue(lores.get(top[CHESTS]).contains("menu.indexer.left count 3"));
        assertSame(m, GUIListener.getActiveGUI(player));
    }

    /** Dónde están, solo a su dueño: a quien tiene su confianza no se le dice ninguna coordenada. */
    @Test void onlyItsOwnerSeesWhereTheyAre() {
        IndexerMenu m = show();
        assertTrue(lores.get(top[CHESTS]).contains("menu.indexer.chests_hint"));
        click(m, CHESTS, ClickType.LEFT);
        assertInstanceOf(IndexerChestsMenu.class, GUIListener.getActiveGUI(player));
        assertEquals("menu.indexer.at world w x 1 y 70 z 9", names.get(top[0]));
        click((IndexerChestsMenu) GUIListener.getActiveGUI(player), 49, ClickType.LEFT, stacks.air());
        assertInstanceOf(IndexerMenu.class, GUIListener.getActiveGUI(player));

        device = new Device(UUID.randomUUID(), type, new BlockPos("w", 1, 2, 3), UUID.randomUUID(), "TRUSTED", DeviceState.OFF, new java.util.HashMap<>(),
                new com.sack.rpgroll.utilities.device.DeviceInventory(0, stacks));
        index.put(device);
        m = show();
        assertFalse(lores.get(top[CHESTS]).contains("menu.indexer.chests_hint"));
        click(m, CHESTS, ClickType.LEFT);
        assertSame(m, GUIListener.getActiveGUI(player));
        assertNull(names.get(top[ACCESS]));
    }

    @Test void losingAccessClosesIt() {
        stock.put(at(1), List.of(stacks.of("STONE", 9)), false);
        IndexerMenu m = show();
        allowed = false;
        click(m, 0, ClickType.LEFT);
        verify(player).closeInventory();
        verifyNoInteractions(withdraw);
        when(session.step(anyLong())).thenReturn(true);
        menus.tick(100, 2_000);                     // o al acabar de leer, sin ningún clic
        verify(player, times(2)).closeInventory();
    }

    /** Encendido mientras alguien lo mira; con el menú cerrado no se lee nada. */
    @Test void itIsLitAndReadsOnlyWhileItIsOpen() {
        IndexerMenu m = show();
        m.open();
        assertEquals(DeviceState.ON, device.state);
        menus.tick(1, 2_000);
        menus.tick(1, 2_000);
        verify(session, times(2)).step(2_000);
        when(session.step(anyLong())).thenReturn(true);
        menus.tick(1, 2_000);
        for (int i = 3; i < 22; i++) menus.tick(1, 2_000);
        verify(session, times(3)).step(2_000);      // hasta el segundo siguiente
        menus.tick(1, 2_000);
        verify(session, times(4)).step(2_000);
        GUIListener.unregisterGUI(player);
        menus.tick(60, 2_000);
        assertEquals(DeviceState.OFF, device.state);
        verify(session, times(4)).step(anyLong());
    }

    /** El de un controlador es el mismo, sobre su pared. */
    @Test void aControllerShowsHowManyDrawersItJoins() {
        put(new com.sack.rpgroll.utilities.store.ControllerType(TestBlocks.def("drawer_controller", "{type: drawer_controller, tier: 2}"),
                () -> BlockLook.of("drawer_controller"), null, stacks));
        fill(at(1), 1);
        IndexerMenu m = show();
        assertEquals("menu.indexer.pieces count 2", names.get(top[CHESTS]));
        click(m, 0, ClickType.LEFT);
        verify(withdraw).take(eq(player), eq(device), eq(List.of(at(1))), any(), eq(64));
    }

    /** Solo en una terminal, con un procesador en su red y permiso. */
    @Test void orderingNeedsATerminalAProcessorAndThePermission() {
        com.sack.rpgroll.utilities.order.Orders orders = mock(com.sack.rpgroll.utilities.order.Orders.class);
        OrderGui.Kit kit = new OrderGui.Kit(orders, new com.sack.rpgroll.utilities.order.Asks(() -> com.sack.rpgroll.utilities.order.Ways.NONE, orders, stacks::kind, null, null, null),
                () -> com.sack.rpgroll.utilities.order.Ways.NONE, () -> items, stacks, menus, tools.rights(), null, null, (p, k) -> k, id -> null, (p, d) -> true, () -> 1, () -> 1, f -> f);
        IndexerMenu.Tools with = new IndexerMenu.Tools(tools.sessions(), withdraw, deposit, fetch, stacks, ask, menus, tools.rights(), tools.people(), kit);
        when(orders.processors(any())).thenReturn(List.of(device));
        new IndexerMenu(player, device, lang, index, trust, Runnable::run, with).open();
        assertNull(names.get(top[IndexerMenu.CRAFT]), "un indexador no");
        put(TERMINAL);
        IndexerMenu m = new IndexerMenu(player, device, lang, index, trust, Runnable::run, with, true, p -> null);
        m.open();
        assertEquals("menu.terminal.craft", names.get(top[IndexerMenu.CRAFT]));
        assertEquals("menu.terminal.orders", names.get(top[IndexerMenu.ORDERS]));
        click(m, IndexerMenu.CRAFT, ClickType.LEFT);
        assertInstanceOf(CraftablesMenu.class, com.sack.rpgroll.gui.listener.GUIListener.getActiveGUI(player));
        m.open();
        click(m, IndexerMenu.ORDERS, ClickType.LEFT);
        assertInstanceOf(OrdersMenu.class, com.sack.rpgroll.gui.listener.GUIListener.getActiveGUI(player));
        when(orders.processors(any())).thenReturn(List.of());
        m.open();
        assertNull(names.get(top[IndexerMenu.CRAFT]));
        click(m, IndexerMenu.CRAFT, ClickType.LEFT);
        assertSame(m, com.sack.rpgroll.gui.listener.GUIListener.getActiveGUI(player));
    }
}
