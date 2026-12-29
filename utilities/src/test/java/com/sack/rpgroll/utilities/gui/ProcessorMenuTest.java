package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.listener.GUIListener;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.index.Session;
import com.sack.rpgroll.utilities.index.TerminalAccess;
import com.sack.rpgroll.utilities.order.Order;
import com.sack.rpgroll.utilities.order.Order.State;
import com.sack.rpgroll.utilities.order.Order.Why;
import com.sack.rpgroll.utilities.order.Orders;
import com.sack.rpgroll.utilities.order.Plan;
import com.sack.rpgroll.utilities.order.ProcessorType;
import com.sack.rpgroll.utilities.order.TestOrders;
import com.sack.rpgroll.utilities.order.Way;
import com.sack.rpgroll.utilities.order.Ways;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import com.sack.rpgroll.utilities.audit.AuditLog;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/** El menú del procesador, con su mesa de verdad, y la lista de pedidos de la terminal. */
class ProcessorMenuTest extends MachineMenuFixture {
    private static final Way STICK = new Way("minecraft:stick", Way.Kind.CRAFT, "crafting_table", 0, List.of(new Way.Need(List.of("PLANKS"), 2)), Map.of("STICK", 4),
            List.of(0, -1, -1, 0, -1, -1, -1, -1, -1), 0, 0, Set.of());
    private static final Plan PLAN = new Plan("STICK", 12, Plan.Verdict.OK, List.of(new Plan.Step("minecraft:stick", 3, List.of("PLANKS")), new Plan.Step("perdida", 1, List.of())),
            Map.of("PLANKS", 6L), Map.of(), Map.of(), 0);

    private final ItemStack[] mine = new ItemStack[36];
    private final AuditLog audit = mock(AuditLog.class);
    private final RecipeItems things = new RecipeItems(id -> Optional.of(stacks.of(id, 1)), s -> Optional.empty(), s -> false, m -> stacks.of(m.name(), 1), stacks);
    private final Orders orders = spy(new Orders(new Orders.Tools(() -> new Orders.Rules(true, 10, 50), () -> new Ways(List.of(STICK)), () -> things, stacks::kind, stacks::kind, null, stacks, null, null,
            () -> null, null, null, null, null, null, (who, d) -> null, new PlayerSaves(() -> { }, audit, stacks::kind), d -> { }, audit, n -> { }, index::byId, at -> true, at -> false, () -> 0, () -> true)));
    private final ProcessorType type = new ProcessorType(TestBlocks.def("crafting_processor", "{type: crafting_processor, tier: 4}"), EnergyConfig.DEFAULTS,
            () -> BlockLook.of("crafting_processor"), stacks, stacks::kind, s -> stacks.kind(s).startsWith("TABLE") ? 3 : 0, (d, n) -> { });
    private final OrderGui.Kit kit = new OrderGui.Kit(orders, null, () -> new Ways(List.of(STICK)), () -> things, stacks, new IndexerMenus(),
            new TerminalAccess((p, d) -> true, (p, at) -> true, index), null, null, null, id -> null, (p, d) -> allowed, () -> 10_000, () -> 10, f -> f.toUpperCase());
    private ProcessorMenu menu;

    @BeforeEach void processor() {
        when(trust.trusted(any())).thenReturn(new java.util.concurrent.CompletableFuture<>());
        PlayerInventory inv = mock(PlayerInventory.class);
        when(inv.getStorageContents()).thenAnswer(i -> mine.clone());
        when(inv.getItem(anyInt())).thenAnswer(i -> mine[i.<Integer>getArgument(0)]);
        doAnswer(i -> mine[i.<Integer>getArgument(0)] = i.getArgument(1)).when(inv).setItem(anyInt(), any());
        when(player.getInventory()).thenReturn(inv);
        when(player.isConnected()).thenReturn(true);
        put(type);
    }

    private void working(State s, Why why, long... done) { has(TestOrders.of(player.getUniqueId(), PLAN, s, why, done)); }

    private void has(Order o) { doReturn(Optional.ofNullable(o)).when(orders).of(device); }

    private void show() {
        menu = new ProcessorMenu(player, device, lang, index, trust, Runnable::run, kit);
        menu.open();
    }

    private void left(int slot) { click(menu, slot, ClickType.LEFT, stacks.air()); }
    private void left(InventoryGUI m, int slot) { click(m, slot, ClickType.LEFT, stacks.air()); }

    private void own(int slot) {
        InventoryClickEvent e = mock(InventoryClickEvent.class);
        when(e.getClick()).thenReturn(ClickType.LEFT);
        when(e.getSlot()).thenReturn(slot);
        when(e.getCurrentItem()).thenReturn(mine[slot]);
        menu.handlePlayerInventoryClick(e);
    }

    private String lore(int slot) { return String.join("|", lores.get(top[slot])); }

    @Test void itsTable() {
        show();
        assertEquals("menu.processor.free", names.get(top[ProcessorMenu.WHAT]));
        assertEquals("menu.processor.no_table", names.get(top[ProcessorMenu.TABLE]));
        mine[3] = stacks.of("TABLE", 2);
        mine[4] = stacks.of("STONE", 1);
        own(4);
        own(3);
        assertEquals(1, mine[3].getAmount());
        assertEquals(3, type.tableTier(device));
        assertEquals("menu.processor.table_hint", lore(ProcessorMenu.TABLE));
        own(3);
        verify(lang).send(player, "menu.processor.has_table");
        assertEquals(1, mine[3].getAmount());
        left(ProcessorMenu.TABLE);
        assertEquals(2, mine[3].getAmount());
        assertEquals(0, type.tableTier(device));
    }

    @Test void theTableStaysWhileItWorksAndIfItDoesNotFit() {
        device.inventory.set(ProcessorType.TABLE, stacks.of("TABLE", 1));
        java.util.Arrays.fill(mine, stacks.of("DIRT", 64));
        show();
        left(ProcessorMenu.TABLE);
        verify(lang).send(player, "menu.indexer.why.full");
        java.util.Arrays.fill(mine, null);
        working(State.WORKING, Why.NONE);
        left(ProcessorMenu.TABLE);
        verify(lang).send(player, "menu.processor.busy");
        assertEquals(3, type.tableTier(device));
        assertNull(mine[0]);
        assertEquals("menu.processor.table_busy", lore(ProcessorMenu.TABLE));
    }

    @Test void eachStepAndWhyItStopped() {
        working(State.WORKING, Why.RECIPE, 2);
        show();
        assertEquals("menu.processor.step done 2 times 3|menu.plan.row.where where menu.ways.crafting", lore(0));
        assertEquals("STICK", stacks.kind(top[0]));
        assertEquals("menu.processor.step done 0 times 1|menu.orders.why.recipe", lore(1));
        assertEquals("menu.plan.amount count 12|menu.orders.who name Sack|menu.orders.state state menu.orders.working|menu.orders.progress percent 50|menu.orders.why.recipe|menu.processor.again_hint", lore(ProcessorMenu.WHAT));
        assertNull(lores.get(top[ProcessorMenu.OUT]));
    }

    @Test void whatItStillWaitsFor() {
        working(State.GATHERING, Why.NONE);
        show();
        assertEquals("PLANKS", stacks.kind(top[0]));
        assertEquals("menu.processor.wants count 6", lore(0));
    }

    /** Lo que no cupo en el almacén se saca a mano. */
    @Test void whatIsInsideComesOutByHand() {
        type.give(device, stacks.of("STICK", 1), 3_000);
        type.give(device, stacks.of("PLANKS", 1), 2);
        working(State.DELIVERING, Why.SPACE);
        show();
        assertEquals("menu.indexer.total count 3,000", lore(0));
        left(ProcessorMenu.OUT);
        assertEquals(36 * 64, java.util.Arrays.stream(mine).mapToInt(ItemStack::getAmount).sum());
        assertEquals(3_000 - 36 * 64, type.held(device, "STICK"));
        left(ProcessorMenu.OUT);
        verify(lang).send(player, "menu.indexer.why.full");
        java.util.Arrays.fill(mine, null);
        left(ProcessorMenu.OUT);
        assertTrue(type.empty(device));
    }

    @Test void cancellingAsksFirst() {
        working(State.WORKING, Why.NONE);
        doNothing().when(orders).cancel(any(), any());
        when(player.getName()).thenReturn("Ana");
        show();
        left(ProcessorMenu.CANCEL);
        InventoryGUI question = GUIListener.getActiveGUI(player);
        assertInstanceOf(ConfirmMenu.class, question);
        verify(orders, never()).cancel(any(), any());
        left(question, 11);
        verify(orders).cancel(device, "Ana");
        assertSame(menu, GUIListener.getActiveGUI(player));
    }

    /** Entre la pregunta y el «sí» acabó y empezó otro: ese no se toca. */
    @Test void theAnswerIsForThatOrderOnly() {
        working(State.WORKING, Why.NONE);
        show();
        left(ProcessorMenu.CANCEL);
        InventoryGUI question = GUIListener.getActiveGUI(player);
        working(State.WORKING, Why.NONE);
        left(question, 11);
        verify(orders, never()).cancel(any(), any());
    }

    @Test void withoutAccessTheNextClickClosesIt() {
        type.give(device, stacks.of("STICK", 1), 3);
        working(State.DELIVERING, Why.SPACE);
        show();
        allowed = false;
        left(ProcessorMenu.OUT);
        assertEquals(3, type.held(device, "STICK"));
        verify(player).closeInventory();
    }

    @Test void pages() {
        has(TestOrders.of(player.getUniqueId(), new Plan("STICK", 1, Plan.Verdict.OK, IntStream.range(0, 50).mapToObj(i -> new Plan.Step("minecraft:stick", i + 1, List.of("PLANKS"))).toList(),
                Map.of(), Map.of(), Map.of(), 0), State.WORKING, Why.NONE));
        show();
        left(53);
        assertTrue(lore(4).contains("times 50"));
        assertNull(top[5]);
        left(45);
        assertTrue(lore(0).contains("times 1"));
    }

    // --- La lista de la terminal ---

    private OrdersMenu list(Device... all) {
        doReturn(List.of(all)).when(orders).processors(any());
        OrdersMenu m = new OrdersMenu(new OrderGui.Place(player, device, lang, mock(Session.class), kit, p -> null, () -> { }));
        m.open();
        return m;
    }

    @Test void theOrdersOfTheNetwork() {
        Device other = machine("crusher", 1, 5, UUID.randomUUID());
        doReturn(Optional.empty()).when(orders).of(other);
        working(State.WORKING, Why.ENERGY, 3);
        OrdersMenu m = list(device, other);
        assertTrue(lore(0).endsWith("menu.orders.progress percent 75|menu.orders.why.energy|menu.orders.cancel_hint"), lore(0));
        assertEquals("menu.orders.free", names.get(top[1]));
        doNothing().when(orders).cancel(any(), any());
        left(m, 0);
        assertSame(m, GUIListener.getActiveGUI(player));
        click(m, 1, ClickType.RIGHT, stacks.air());
        click(m, 0, ClickType.RIGHT, stacks.air());
        left(GUIListener.getActiveGUI(player), 15);
        verify(orders, never()).cancel(any(), any());
        click(m, 0, ClickType.RIGHT, stacks.air());
        left(GUIListener.getActiveGUI(player), 11);
        verify(orders).cancel(eq(device), any());
    }

    /** El de otra persona, en un procesador que no puede usar. */
    @Test void someoneElsesIsNotCancelled() {
        has(TestOrders.of(UUID.randomUUID(), PLAN, State.WORKING, Why.NONE));
        allowed = false;
        OrdersMenu m = list(device);
        assertFalse(lore(0).contains("cancel_hint"));
        click(m, 0, ClickType.RIGHT, stacks.air());
        assertSame(m, GUIListener.getActiveGUI(player));
        has(TestOrders.cancelled(TestOrders.of(player.getUniqueId(), PLAN, State.WORKING, Why.NONE)));
        m.build();
        assertTrue(lore(0).contains("menu.orders.returning") && !lore(0).contains("cancel_hint"));
    }

    @Test void whichMachineStopsItAndWhere() {
        Order o = TestOrders.of(player.getUniqueId(), PLAN, State.WORKING, Why.LIQUID);
        TestOrders.at(o, "", "water", new com.sack.rpgroll.utilities.device.BlockPos("w", 4, 5, 6));
        has(o);
        show();
        assertTrue(lore(ProcessorMenu.WHAT).endsWith("|menu.orders.why.liquid what WATER|menu.orders.where x 4 y 5 z 6"), lore(ProcessorMenu.WHAT));
        o = TestOrders.of(player.getUniqueId(), PLAN, State.WORKING, Why.MACHINE);
        TestOrders.at(o, "none", "crusher", null);
        has(o);
        show();
        assertTrue(lore(ProcessorMenu.WHAT).endsWith("|menu.orders.why.machine_none what crusher"), lore(ProcessorMenu.WHAT));
    }
}
