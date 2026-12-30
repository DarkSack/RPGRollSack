package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.utilities.order.TestOrders;
import com.sack.rpgroll.utilities.order.Order;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.index.Session;
import com.sack.rpgroll.utilities.index.Stock;
import com.sack.rpgroll.utilities.index.TerminalAccess;
import com.sack.rpgroll.utilities.index.TerminalAccess.Right;
import com.sack.rpgroll.utilities.order.Asks;
import com.sack.rpgroll.utilities.order.Orders;
import com.sack.rpgroll.utilities.order.Orders.Did;
import com.sack.rpgroll.utilities.order.Plan;
import com.sack.rpgroll.utilities.order.Way;
import com.sack.rpgroll.utilities.order.Ways;
import com.sack.rpgroll.utilities.pipe.IndexerType;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Los menús para pedir desde una terminal: lo que se puede pedir, el plan y las otras maneras. */
class OrderMenusTest extends MachineMenuFixture {
    private static final IndexerType TERMINAL = new IndexerType(TestBlocks.def("terminal_storage", "{type: terminal, tier: 3}"), () -> BlockLook.of("terminal_storage"));
    private static final List<Integer> ONE = List.of(0, -1, -1, -1, -1, -1, -1, -1, -1);
    private static final Way OAK = way("minecraft:planks", "OAK_LOG", "PLANKS", 4);
    private static final Way BIRCH = way("minecraft:planks2", "BIRCH_LOG", "PLANKS", 4);
    private static final Way STICK = way("minecraft:stick", "PLANKS", "STICK", 4);

    private final Orders orders = mock(Orders.class);
    private final Session session = mock(Session.class);
    private final Stock stock = new Stock(stacks, stacks::kind, stacks::kind);
    private final Deque<Runnable> async = new ArrayDeque<>();
    private final List<Way> ways = new ArrayList<>(List.of(OAK, BIRCH, STICK));
    private final TerminalAccess rights = new TerminalAccess((p, d) -> allowed, (p, at) -> true, index);
    private boolean now = true;
    private Consumer<String> typed;
    private Consumer<String> searched;
    private int backs;
    private OrderGui.Kit kit;

    private static Way way(String id, String from, String to, int n) {
        return new Way(id, Way.Kind.CRAFT, "crafting_table", 0, List.of(new Way.Need(List.of(from), 1)), Map.of(to, n), ONE, 0, 0, Set.of());
    }

    @BeforeEach void terminal() {
        when(player.isConnected()).thenReturn(true);
        when(session.stock()).thenReturn(stock);
        when(orders.craftEnergy()).thenReturn(50L);
        when(orders.speed(any(), any())).thenReturn(1.0);
        when(orders.start(any(), any(), any(), any(), anyBoolean())).thenReturn(Did.OK);
        put(TERMINAL);
        has("OAK_LOG", 10);
        kit = new OrderGui.Kit(orders, new Asks(() -> new Ways(ways), orders, stacks::kind, () -> new Asks.Limits(100_000, 2_000_000_000L), r -> {
            if (now) r.run(); else async.add(r);
        }, Runnable::run), () -> new Ways(ways), () -> new com.sack.rpgroll.utilities.recipe.RecipeItems(id -> java.util.Optional.of(stacks.of(id, 1)), s -> java.util.Optional.empty(), s -> false,
                m -> stacks.of(m.name(), 1), stacks), stacks, new IndexerMenus(), rights, (p, t, icon, cur, then) -> typed = then, (p, d, cur, then) -> searched = then,
                (p, k) -> k, id -> null, (p, d) -> allowed, () -> 10_000, () -> 10, f -> f);
    }

    private void has(String kind, int n) { stock.put(new BlockPos("w", kind.hashCode(), 1, 1), List.of(stacks.of(kind, n)), false); }

    private OrderGui.Place place() {
        return new OrderGui.Place(player, device, lang, session, kit, p -> allowed ? null : "menu.device.gone", () -> backs++);
    }

    private void click(InventoryGUI m, int slot, ClickType c) { click(m, slot, c, stacks.air()); }
    private void left(InventoryGUI m, int slot) { click(m, slot, ClickType.LEFT); }
    private String kind(int slot) { return top[slot] == null || !stacks.kind(top[slot]).matches("[A-Z_]+") ? null : stacks.kind(top[slot]); }
    private String lore(int slot) { return String.join("|", lores.get(top[slot])); }
    private int slot(String kind) { return Arrays.stream(top).map(s -> s == null || buttons.containsKey(s) ? null : stacks.kind(s)).toList().indexOf(kind); }
    private InventoryGUI active() { return GUIListener.getActiveGUI(player); }

    private PlanMenu plan(String key, long n) {
        PlanMenu m = new PlanMenu(place(), key, n);
        m.open();
        return m;
    }

    // --- Lo que se puede pedir ---

    @Test void whatCanBeOrderedAndHowMuchThereIs() {
        has("STICK", 7);
        CraftablesMenu m = new CraftablesMenu(place());
        m.open();
        assertEquals(List.of("PLANKS", "STICK"), List.of(kind(0), kind(1)));
        assertEquals("menu.craftables.has count 0|menu.craftables.hint", lore(0));
        assertEquals("menu.craftables.has count 7|menu.craftables.hint", lore(1));
        left(m, CraftablesMenu.SEARCH);
        searched.accept(" stí ");
        assertEquals("STICK", kind(0));
        assertNull(top[1]);
        click(m, CraftablesMenu.SEARCH, ClickType.RIGHT);
        assertEquals("PLANKS", kind(0));
        left(m, CraftablesMenu.BACK);
        assertEquals(1, backs);
    }

    @Test void theAmountIsChecked() {
        CraftablesMenu m = new CraftablesMenu(place());
        m.open();
        for (String bad : List.of("0", "-1", "1e9", "diez", "", "10001", "99999999999999999999", "3.5")) {
            left(m, 0);
            typed.accept(bad);
            assertSame(m, active(), bad);
        }
        verify(lang, times(8)).send(player, "menu.craftables.bad_amount", "max", "10,000");
        left(m, 0);
        typed.accept(" 10000 ");
        assertInstanceOf(PlanMenu.class, active());
    }

    /** Mil quinientas cosas: solo se dibujan las de la página. */
    @Test void manyThings() {
        for (int i = 0; i < 1_500; i++) ways.add(way("minecraft:x" + i, "OAK_LOG", "X" + i, 1));
        CraftablesMenu m = new CraftablesMenu(place());
        m.open();
        assertTrue(Arrays.stream(top).limit(45).allMatch(Objects::nonNull));
        left(m, 53);
        assertNotNull(top[45]);
    }

    // --- El plan ---

    @Test void thePlanSaysWhatItSpendsAndMakes() {
        has("PLANKS", 2);
        plan("STICK", 9);
        assertEquals(List.of("PLANKS", "OAK_LOG", "STICK", "PLANKS", "PLANKS", "STICK").stream().sorted().toList(),
                Arrays.stream(top).limit(45).filter(Objects::nonNull).map(stacks::kind).sorted().toList());
        assertEquals("menu.plan.row.spends count 2|menu.plan.row.after count 0|menu.plan.ban_hint", lore(0));
        assertEquals("menu.plan.row.spends count 1|menu.plan.row.after count 9|menu.plan.ban_hint", lore(1));
        assertEquals("menu.plan.start", names.get(top[PlanMenu.START]));
        assertTrue(lore(PlanMenu.INFO).contains("menu.plan.energy count 200"), lore(PlanMenu.INFO));
    }

    @Test void itStartsOnceEvenWithTwoClicks() {
        PlanMenu m = plan("PLANKS", 8);
        now = false;
        left(m, PlanMenu.POCKET);
        left(m, PlanMenu.START);
        left(m, PlanMenu.START);
        assertEquals("menu.plan.calculating", names.get(top[PlanMenu.START]));
        async.forEach(Runnable::run);
        verify(orders, times(1)).start(eq(player), eq(device), eq(session), argThat(p -> p.amount() == 8 && p.spends().equals(Map.of("OAK_LOG", 2L))), eq(true));
        assertEquals(1, backs);
    }

    @Test void ifSomethingChangedItShowsTheNewOneInstead() {
        PlanMenu m = plan("PLANKS", 8);
        stock.put(new BlockPos("w", "OAK_LOG".hashCode(), 1, 1), List.of(stacks.of("OAK_LOG", 1)), false);
        has("BIRCH_LOG", 5);
        left(m, PlanMenu.START);
        verify(orders, never()).start(any(), any(), any(), any(), anyBoolean());
        verify(lang).send(player, "menu.plan.why.changed");
        assertEquals("BIRCH_LOG", kind(0));
        left(m, PlanMenu.START);
        verify(orders).start(any(), any(), any(), any(), eq(false));
    }

    @Test void withoutRoomForItItSaysWhy() {
        when(orders.start(any(), any(), any(), any(), anyBoolean())).thenReturn(Did.NO_PROCESSOR);
        PlanMenu m = plan("PLANKS", 8);
        left(m, PlanMenu.START);
        verify(lang).send(player, "menu.plan.why.no_processor");
        assertSame(m, active());
        assertEquals("menu.plan.start", names.get(top[PlanMenu.START]));
    }

    @Test void whatIsMissingAndAsMuchAsPossible() {
        PlanMenu m = plan("PLANKS", 100);
        assertEquals("menu.plan.missing", names.get(top[PlanMenu.START]));
        assertTrue(lore(0).startsWith("menu.plan.row.missing count 15"), lore(0));
        left(m, PlanMenu.START);
        verify(orders, never()).start(any(), any(), any(), any(), anyBoolean());
        left(m, PlanMenu.LESS);
        assertEquals("menu.plan.start", names.get(top[PlanMenu.START]));
        assertTrue(lore(PlanMenu.AMOUNT).startsWith("menu.plan.amount count 40"), lore(PlanMenu.AMOUNT));
        assertNotEquals("menu.plan.less", names.get(top[PlanMenu.LESS]));
    }

    @Test void notEvenOne() {
        stock.forget(new BlockPos("w", "OAK_LOG".hashCode(), 1, 1));
        left(plan("PLANKS", 3), PlanMenu.LESS);
        verify(lang).send(player, "menu.plan.why.none");
    }

    @Test void whatIsNotToBeSpent() {
        has("BIRCH_LOG", 3);
        PlanMenu m = plan("PLANKS", 8);
        assertEquals("OAK_LOG", kind(0));
        assertNotEquals("menu.plan.forget count 1", names.get(top[PlanMenu.FORGET]));
        click(m, 0, ClickType.RIGHT);
        assertEquals(Set.of("OAK_LOG"), Asks.banned(device));
        assertEquals("BIRCH_LOG", kind(0));
        assertTrue(device.dirty, "se recuerda en la terminal");
        left(m, PlanMenu.FORGET);
        assertEquals(Set.of(), Asks.banned(device));
        assertEquals("OAK_LOG", kind(0));
    }

    @Test void theAmountCanBeChanged() {
        PlanMenu m = plan("PLANKS", 8);
        left(m, PlanMenu.AMOUNT);
        typed.accept("12");
        assertTrue(lore(PlanMenu.AMOUNT).startsWith("menu.plan.amount count 12"));
        left(m, PlanMenu.BACK);
        assertEquals(1, backs);
    }

    /** Una respuesta que llega con otro menú delante no lo pisa. */
    @Test void anAnswerThatComesLateChangesNothing() {
        now = false;
        plan("PLANKS", 8);
        CraftablesMenu other = new CraftablesMenu(place());
        other.open();
        async.forEach(Runnable::run);
        assertSame(other, active());
    }

    @Test void withoutThePermissionTheNextClickClosesIt() {
        PlanMenu m = plan("PLANKS", 8);
        TerminalAccess.set(device, UUID.randomUUID(), EnumSet.of(Right.SEE));
        allowed = false;
        left(m, PlanMenu.START);
        verify(orders, never()).start(any(), any(), any(), any(), anyBoolean());
        verify(player).closeInventory();
    }

    /** Quien puede pedir pero no sacar: va siempre al almacén. */
    @Test void withoutTakingItOnlyGoesToTheStore() {
        device = put(TERMINAL);
        Device theirs = new Device(UUID.randomUUID(), TERMINAL, new BlockPos("w", 1, 2, 3), UUID.randomUUID(), "TRUSTED", device.state(), new java.util.HashMap<>(), device.inventory);
        index.remove(device.id);
        index.put(theirs);
        device = theirs;
        when(player.hasPermission("rpgutilities.machine.use")).thenReturn(true);
        TerminalAccess.set(theirs, player.getUniqueId(), EnumSet.of(Right.SEE, Right.ORDER));
        PlanMenu m = plan("PLANKS", 8);
        assertNull(lores.get(top[PlanMenu.POCKET]));
        left(m, PlanMenu.POCKET);
        left(m, PlanMenu.START);
        verify(orders).start(any(), any(), any(), any(), eq(false));
    }

    // --- Otras maneras ---

    @Test void anotherWayIsChosenAndRemembered() {
        has("BIRCH_LOG", 3);
        PlanMenu m = plan("PLANKS", 8);
        left(m, slot("PLANKS"));
        assertInstanceOf(WaysMenu.class, active());
        assertEquals("menu.ways.need count 1 item item.OAK_LOG|menu.ways.gives count 4 item item.PLANKS|menu.ways.hint", lore(0));
        left(active(), 1);
        assertEquals(Map.of("PLANKS", BIRCH.id()), Asks.preferred(device));
        assertSame(m, active());
        assertEquals("BIRCH_LOG", kind(0));
        left(m, slot("PLANKS"));
        assertTrue(lore(1).endsWith("menu.plan.preferred"));
        left(active(), WaysMenu.AUTO);
        assertEquals(Map.of(), Asks.preferred(device));
        assertEquals("OAK_LOG", kind(0));
    }

    @Test void itReadsAgainWhileOpen() {
        CraftablesMenu m = new CraftablesMenu(place());
        m.open();
        when(session.step(anyLong())).thenReturn(true);
        has("STICK", 3);
        assertTrue(m.tick(20, 1));
        assertTrue(lore(1).startsWith("menu.craftables.has count 3"));
        allowed = false;
        assertFalse(m.tick(40, 1));
        verify(player).closeInventory();
    }

    @Test void theTimeIsReadable() {
        assertEquals(List.of("0:09", "1:05", "2:03:09"), List.of(OrderGui.time(9), OrderGui.time(65), OrderGui.time(7_389)));
    }

    // --- Volver a pedir lo que falta ---

    private Order stuck(java.util.UUID who) {
        Order o = TestOrders.of(who, new Plan("STICK", 12, Plan.Verdict.OK, List.of(new Plan.Step("minecraft:stick", 3, List.of("PLANKS"))), Map.of(), Map.of(), Map.of(), 0), Order.State.WORKING, Order.Why.LOST);
        when(orders.processors(any())).thenReturn(List.of(device));
        when(orders.of(device)).thenReturn(java.util.Optional.of(o));
        when(orders.stuck(device)).thenReturn(true);
        when(orders.rest(device, o)).thenReturn(8L);
        when(orders.again(any(), any(), any(), any(), any(), any())).thenReturn(Did.OK);
        return o;
    }

    private OrdersMenu list() {
        OrdersMenu m = new OrdersMenu(place());
        m.open();
        return m;
    }

    @Test void whatIsMissingIsOrderedAgain() {
        stuck(player.getUniqueId());
        OrdersMenu all = list();
        assertTrue(lore(0).contains("menu.orders.again_hint"), lore(0));
        left(all, 0);
        PlanMenu m = (PlanMenu) active();
        assertEquals("menu.plan.rest count 8", lore(PlanMenu.AMOUNT));
        assertNull(names.get(top[PlanMenu.POCKET]));
        assertEquals("menu.plan.again", names.get(top[PlanMenu.START]));
        left(m, PlanMenu.AMOUNT);
        assertNull(typed);
        left(m, PlanMenu.START);
        verify(orders).again(eq(player), eq(device), eq(session), eq(device), any(), argThat(p -> p.key().equals("STICK") && p.amount() == 8 && p.spends().equals(Map.of("OAK_LOG", 1L))));
        verify(orders, never()).start(any(), any(), any(), any(), anyBoolean());
        assertInstanceOf(OrdersMenu.class, active());
    }

    @Test void itMovedOnMeanwhile() {
        stuck(player.getUniqueId());
        left(list(), 0);
        PlanMenu m = (PlanMenu) active();
        when(orders.stuck(device)).thenReturn(false);
        left(m, PlanMenu.START);
        verify(lang).send(player, "menu.plan.why.over");
        verify(orders, never()).again(any(), any(), any(), any(), any(), any());
        assertInstanceOf(OrdersMenu.class, active());
    }

    /** Acabó y ese procesador ya tiene otro, también parado. */
    @Test void itIsAnotherOrderNow() {
        stuck(player.getUniqueId());
        left(list(), 0);
        PlanMenu m = (PlanMenu) active();
        stuck(player.getUniqueId());
        left(m, PlanMenu.START);
        verify(lang).send(player, "menu.plan.why.over");
        assertInstanceOf(OrdersMenu.class, active());
    }

    @Test void someoneElsesIsNotOrderedAgain() {
        stuck(java.util.UUID.randomUUID());
        OrdersMenu all = list();
        assertFalse(lore(0).contains("again_hint"));
        left(all, 0);
        assertSame(all, active());
    }
}
