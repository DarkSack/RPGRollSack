package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.index.Session;
import com.sack.rpgroll.utilities.index.Stock;
import com.sack.rpgroll.utilities.index.TerminalAccess;
import com.sack.rpgroll.utilities.machine.Crafting;
import com.sack.rpgroll.utilities.order.Order;
import com.sack.rpgroll.utilities.order.Order.State;
import com.sack.rpgroll.utilities.order.Order.Why;
import com.sack.rpgroll.utilities.order.Orders;
import com.sack.rpgroll.utilities.order.Orders.Did;
import com.sack.rpgroll.utilities.order.Orders.Event;
import com.sack.rpgroll.utilities.order.Orders.Note;
import com.sack.rpgroll.utilities.order.Plan;
import com.sack.rpgroll.utilities.order.Planner;
import com.sack.rpgroll.utilities.order.ProcessorType;
import com.sack.rpgroll.utilities.order.Way;
import com.sack.rpgroll.utilities.order.Ways;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.bukkit.Material.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/** Un pedido con lo del juego y las mesas, de principio a fin. Las claves son los nombres de las pilas. */
class OrdersTest extends IndexerFixture {
    static final UUID ANA = new UUID(0, 7);

    static Way craft(String id, String out, int n, List<Integer> grid, Way.Need... needs) {
        return new Way(id, Way.Kind.CRAFT, "crafting_table", 0, List.of(needs), Map.of(out, n), grid, 0, 0, Set.of());
    }

    static Way.Need need(int n, String... keys) { return new Way.Need(List.of(keys), n); }

    static final List<Integer> ONE = List.of(0, -1, -1, -1, -1, -1, -1, -1, -1);
    static final Way PLANKS = craft("minecraft:planks", "OAK_PLANKS", 4, ONE, need(1, "OAK_LOG"));
    static final Way CHESTS = craft("minecraft:chest", "CHEST", 1, List.of(0, 0, 0, 0, -1, 0, 0, 0, 0), need(8, "OAK_PLANKS", "BIRCH_PLANKS"));
    static final Way CAKE = new Way("minecraft:cake", Way.Kind.CRAFT, "crafting_table", 0, List.of(need(3, "MILK_BUCKET")), Map.of("CAKE", 1, "BUCKET", 3),
            List.of(0, 0, 0, -1, -1, -1, -1, -1, -1), 0, 0, Set.of());
    static final Way GEAR = new Way("gear", Way.Kind.TABLE, "station_industrial", 2, List.of(need(4, "IRON_INGOT")), Map.of("IRON_BLOCK", 1), List.of(), 0, 1_000, Set.of());
    /** De una en una, y ninguna igual a otra. */
    static final Way BATTERY = new Way("battery", Way.Kind.TABLE, "station_basic", 1, List.of(need(1, "REDSTONE")), Map.of("battery", 1), List.of(), 0, 0, Set.of());

    final Set<Way> recipes = new HashSet<>(List.of(PLANKS, CHESTS, CAKE, GEAR, BATTERY));
    final Set<BlockPos> closed = new HashSet<>();
    final Set<UUID> online = new HashSet<>();
    final List<Note> notes = new ArrayList<>();
    final List<Device> saved = new ArrayList<>();
    final AuditLog audit = mock(AuditLog.class);
    final TerminalAccess rights = new TerminalAccess((p, d) -> true, (p, at) -> !closed.contains(at), index);
    final ItemStack[] mine = new ItemStack[36];
    final Player ana = player(mine);
    boolean watching;
    boolean enabled = true;
    int batteries;
    String wrong;
    final com.sack.rpgroll.utilities.recipe.RecipeItems items = new com.sack.rpgroll.utilities.recipe.RecipeItems(
            id -> Optional.of(STACKS.of(id.equals("battery") ? "battery#" + batteries++ : id, 1)), s -> Optional.empty(), s -> STACKS.kind(s).startsWith("battery"),
            m -> STACKS.of(m.name(), 1), STACKS);
    final Crafting.Cached crafting = new Crafting.Cached(grid -> {
        String all = grid.stream().map(s -> STACKS.empty(s) ? "-" : STACKS.kind(s)).toList().toString();
        if (wrong != null) return Optional.of(new Crafting.Result("minecraft", STACKS.of(wrong, 1), List.of()));
        if (all.startsWith("[MILK_BUCKET")) return Optional.of(new Crafting.Result("minecraft", STACKS.of("CAKE", 1), List.of(STACKS.of("BUCKET", 1), STACKS.of("BUCKET", 1), STACKS.of("BUCKET", 1))));
        if (all.startsWith("[OAK_LOG")) return Optional.of(new Crafting.Result("minecraft", STACKS.of("OAK_PLANKS", 4), List.of()));
        return Optional.of(new Crafting.Result("minecraft", STACKS.of("CHEST", 1), List.of()));
    });
    final Orders orders = new Orders(new Orders.Tools(() -> new Orders.Rules(enabled, 10, 50), () -> new Ways(recipes), () -> items, this::key, STACKS::kind, crafting, STACKS, nets, chests,
            () -> null, rights, world, (a, b) -> a.owner.equals(b.owner), index::at, id -> online.contains(id) ? ana : null, (who, d) -> watching ? ana : null,
            new PlayerSaves(() -> { }, audit, STACKS::kind), saved::add, audit, notes::add));
    final ProcessorType PROCESSOR = new ProcessorType(TestBlocks.def("crafting_processor", "{type: crafting_processor, tier: 4}"), EnergyConfig.DEFAULTS,
            () -> BlockLook.of("crafting_processor"), STACKS, this::key, s -> STACKS.kind(s).startsWith("table") ? STACKS.kind(s).charAt(5) - '0' : 0, orders::tick);
    final Device terminal = put(TERMINAL, at(1, 0, -1));
    Device processor;

    private String key(ItemStack s) { return STACKS.kind(s).startsWith("battery") ? "battery" : items.exactKey(s); }

    static Player player(ItemStack[] slots) {
        Player p = mock(Player.class);
        PlayerInventory inv = mock(PlayerInventory.class);
        when(inv.getStorageContents()).thenAnswer(i -> slots.clone());
        doAnswer(i -> slots[i.<Integer>getArgument(0)] = i.getArgument(1)).when(inv).setItem(anyInt(), any());
        when(p.getInventory()).thenReturn(inv);
        when(p.getName()).thenReturn("Ana");
        when(p.getUniqueId()).thenReturn(ANA);
        when(p.hasPermission("rpgutilities.machine.use")).thenReturn(true);
        return p;
    }

    @BeforeEach void ready() {
        for (int x = 1; x <= 8; x++) put(PIPE, at(x, 0, 0));
        processor = processor(at(2, 0, -1), 0);
        online.add(ANA);
        STACKS.max = k -> k.startsWith("battery") || k.contains("BUCKET") && !k.equals("BUCKET") ? 1 : 64;
    }

    private Device processor(BlockPos p, int table) {
        Device d = put(PROCESSOR, p);
        if (table > 0) d.inventory.set(ProcessorType.TABLE, STACKS.of("table" + table, 1));
        EnergySpec.setStored(d, PROCESSOR.energy().capacity());
        return d;
    }

    private Session see() {
        nets.forget();
        Session s = new Session(false, terminal, new Stock(STACKS, STACKS::kind, STACKS::kind), nets, chests, at -> rights.reaches(ana, terminal, at), STACKS, () -> 0, null);
        s.step(Long.MAX_VALUE);
        return s;
    }

    private Plan plan(Session seen, String key, long n, int table) {
        Map<String, Long> stock = seen.stock().keys(items::exactKey);
        orders.claimed(terminal).forEach((k, c) -> stock.merge(k, -c, Long::sum));
        return new Planner(new Ways(recipes), 100_000, Long.MAX_VALUE, () -> 0).plan(new Planner.Ask(key, n, stock, Map.of(), w -> w.tier() <= table, Map.of(), Set.of()));
    }

    private Did ask(String key, long n, int table, boolean pocket) {
        Session seen = see();
        return orders.start(ana, terminal, seen, plan(seen, key, n, table), pocket);
    }

    private void run(int times) { for (int i = 0; i < times; i++) PROCESSOR.tick(processor, 10); }

    /** Hasta que acabe: mirar dónde guardar puede llevarle varias vueltas si el equipo va lento. */
    private void finish() {
        for (int i = 0; i < 2_000 && !orders.free(processor); i++) run(1);
        assertTrue(orders.free(processor), () -> order().state() + " " + order().why());
    }

    private void until(Why why) {
        for (int i = 0; i < 2_000 && order().why() != why; i++) run(1);
        assertEquals(why, order().why());
    }

    private Order order() { return orders.of(processor).orElseThrow(); }

    private int carried(String kind) {
        int n = 0;
        for (ItemStack s : mine) if (!STACKS.empty(s) && STACKS.kind(s).equals(kind)) n += s.getAmount();
        return n;
    }

    /** Todo lo que hay, esté donde esté. */
    private Map<String, Long> everything() {
        Map<String, Long> out = new HashMap<>();
        boxes.values().forEach(b -> { for (ItemStack s : b) if (!STACKS.empty(s)) out.merge(STACKS.kind(s), (long) s.getAmount(), Long::sum); });
        for (int i = 0; i < ProcessorType.KINDS; i++) if (processor.bins.amount(i) > 0) out.merge(STACKS.kind(processor.bins.item(i)), processor.bins.amount(i), Long::sum);
        for (ItemStack s : mine) if (!STACKS.empty(s)) out.merge(STACKS.kind(s), (long) s.getAmount(), Long::sum);
        return out;
    }

    // --- De principio a fin ---

    @Test void fromLogsToChests() {
        chest(at(3, 1, 0), of(OAK_LOG, 20));
        chest(at(4, 1, 0), of(OAK_LOG, 5));

        assertEquals(Did.OK, ask("CHEST", 9, 0, false));
        assertEquals(State.GATHERING, order().state());
        run(1);
        assertEquals(State.WORKING, order().state());
        assertEquals(DeviceState.PROCESSING, processor.state());
        assertEquals(18, PROCESSOR.held(processor, "OAK_LOG"));
        assertEquals(7, count(at(3, 1, 0), OAK_LOG) + count(at(4, 1, 0), OAK_LOG));
        run(1);
        assertEquals(5, order().done(0), "diez por segundo");
        finish();
        run(1);

        assertEquals(DeviceState.OFF, processor.state());
        assertEquals(9, count(at(3, 1, 0), CHEST) + count(at(4, 1, 0), CHEST));
        assertEquals(Map.of("OAK_LOG", 7L, "CHEST", 9L), everything());
        assertEquals(EnergySpec.stored(processor), PROCESSOR.energy().capacity() - 27 * 50);
        assertEquals(List.of(new Note(ANA, Event.DONE, "CHEST", 9)), notes);
        assertTrue(saved.contains(processor));
        verify(audit).record(eq("Ana"), eq("order.start"), any(), any());
        verify(audit).record(any(), eq("order.done"), any(), any());
    }

    @Test void theTableDoesItsOwn() {
        chest(at(3, 1, 0), of(IRON_INGOT, 64));
        assertEquals(Did.NO_PROCESSOR, ask("IRON_BLOCK", 2, 2, false), "sin mesa");
        processor.inventory.set(ProcessorType.TABLE, STACKS.of("table2", 1));

        assertEquals(Did.OK, ask("IRON_BLOCK", 2, 2, false));
        finish();
        assertEquals(Map.of("IRON_INGOT", 56L, "IRON_BLOCK", 2L), everything());
        assertEquals(PROCESSOR.energy().capacity() - 2_000, EnergySpec.stored(processor));
    }

    @Test void theBucketsComeBack() {
        chest(at(3, 1, 0), of(MILK_BUCKET, 1), of(MILK_BUCKET, 1), of(MILK_BUCKET, 1));
        assertEquals(Did.OK, ask("CAKE", 1, 0, false));
        finish();
        assertEquals(Map.of("CAKE", 1L, "BUCKET", 3L), everything());
    }

    /** Cada una es distinta: no pueden juntarse. */
    @Test void batteriesKeepTheirOwnCharge() {
        chest(at(3, 1, 0), of(REDSTONE, 64));
        processor.inventory.set(ProcessorType.TABLE, STACKS.of("table1", 1));
        assertEquals(Did.OK, ask("battery", 12, 1, false));
        finish();
        assertEquals(12, everything().keySet().stream().filter(k -> k.startsWith("battery#")).count());
    }

    @Test void moreBatteriesThanItCanHoldGoOutAsTheyAreMade() {
        for (int x = 3; x <= 8; x++) for (int y : new int[]{1, -1}) chest(at(x, y, 0));
        boxes.get(at(3, 1, 0))[0] = of(REDSTONE, 64);
        for (int i = 1; i < 5; i++) boxes.get(at(3, 1, 0))[i] = of(REDSTONE, 64);
        processor.inventory.set(ProcessorType.TABLE, STACKS.of("table1", 1));
        assertEquals(Did.OK, ask("battery", 300, 1, false));
        finish();
        assertEquals(300, everything().keySet().stream().filter(k -> k.startsWith("battery#")).count());
    }

    // --- A dónde va ---

    @Test void toWhoAskedIfTheyAreThere() {
        chest(at(3, 1, 0), of(OAK_LOG, 2));
        ask("OAK_PLANKS", 6, 0, true);
        watching = true;
        finish();
        assertEquals(6 + 2, carried("OAK_PLANKS") + count(at(3, 1, 0), OAK_PLANKS));
        assertTrue(carried("OAK_PLANKS") >= 6);
    }

    @Test void toTheStoreIfTheyLeft() {
        chest(at(3, 1, 0), of(OAK_LOG, 2));
        ask("OAK_PLANKS", 6, 0, true);
        finish();
        assertEquals(0, carried("OAK_PLANKS"));
        assertEquals(8, count(at(3, 1, 0), OAK_PLANKS));
    }

    @Test void whatDoesNotFitWaitsInsideAndTriesEveryMinute() {
        chest(at(3, 1, 0), of(OAK_LOG, 64));
        java.util.Arrays.fill(boxes.get(at(3, 1, 0)), 1, 27, of(DIRT, 64));
        ask("OAK_PLANKS", 4, 0, false);
        until(Why.SPACE);
        assertEquals(DeviceState.OUTPUT_FULL, processor.state());
        assertEquals(Did.NO_PROCESSOR, ask("OAK_PLANKS", 4, 0, false), "no acepta otro hasta vaciarse");
        boxes.get(at(3, 1, 0))[2] = null;
        run(60);
        assertFalse(orders.free(processor), "aún no ha pasado el minuto");
        finish();
        assertEquals(4, count(at(3, 1, 0), OAK_PLANKS));
    }

    /** Con quien pidió y el dueño fuera, a una protección no se le puede preguntar; a lo de Utilities, sí. */
    @Test void withNobodyToAskOnlyPiecesReceive() {
        chest(at(3, 1, 0), of(OAK_LOG, 1));
        ask("OAK_PLANKS", 4, 0, false);
        run(2);
        online.clear();
        world.online = false;
        until(Why.SPACE);
        drawer(at(4, 1, 0), OAK_PLANKS, 1);
        index.put(stores.get(at(4, 1, 0)));
        nets.forget();
        finish();
        assertEquals(5, stores.get(at(4, 1, 0)).bins.amount(0));
    }

    // --- Pararse ---

    @Test void withoutEnergyItWaitsAndGoesOn() {
        chest(at(3, 1, 0), of(OAK_LOG, 3));
        ask("OAK_PLANKS", 12, 0, false);
        EnergySpec.setStored(processor, 70);
        run(3);
        assertEquals(1, order().done(0));
        assertEquals(Why.ENERGY, order().why());
        assertEquals(DeviceState.NO_ENERGY, processor.state());
        assertEquals("rpgroll_utilities:crafting_processor_stop", PROCESSOR.model(processor.state()));
        EnergySpec.setStored(processor, 1_000);
        finish();
        assertEquals(12, count(at(3, 1, 0), OAK_PLANKS));
    }

    /** Lo que diga la mesa del juego manda sobre el plan. */
    @Test void aRecipeThatGivesSomethingElseSpendsNothing() {
        chest(at(3, 1, 0), of(OAK_LOG, 3));
        ask("OAK_PLANKS", 12, 0, false);
        wrong = "DIRT";
        run(3);
        assertEquals(Why.RECIPE, order().why());
        assertEquals(Map.of("OAK_LOG", 3L), everything());
    }

    @Test void aRecipeThatIsGoneStops() {
        chest(at(3, 1, 0), of(OAK_LOG, 6));
        ask("CHEST", 3, 0, false);
        recipes.remove(CHESTS);
        run(10);
        assertEquals(Why.RECIPE, order().why());
        assertEquals(6, order().done(0), "lo que se puede, se hace");
        recipes.add(CHESTS);
        finish(); // si vuelve, sigue solo
    }

    @Test void aRecipeThatNowAsksForMoreIsLost() {
        chest(at(3, 1, 0), of(OAK_LOG, 6));
        ask("CHEST", 3, 0, false);
        recipes.remove(CHESTS);
        recipes.add(craft("minecraft:chest", "CHEST", 1, CHESTS.grid(), need(20, "OAK_PLANKS")));
        run(10);
        assertEquals(Why.LOST, order().why());
        assertEquals(1, order().done(1));
    }

    // --- Cancelar ---

    @Test void cancellingGivesEverythingBack() {
        chest(at(3, 1, 0), of(OAK_LOG, 64), of(OAK_LOG, 64));
        for (int when = 0; when < 6; when++) {
            chest(at(3, 1, 0), of(OAK_LOG, 64), of(OAK_LOG, 64));
            notes.clear();
            assertEquals(Did.OK, ask("CHEST", 60, 0, false));
            run(when);
            orders.cancel(processor, "Ana");
            finish();
            Map<String, Long> all = everything();
            assertEquals(128 * 4, all.getOrDefault("OAK_LOG", 0L) * 4 + all.getOrDefault("OAK_PLANKS", 0L) + all.getOrDefault("CHEST", 0L) * 8, "tras " + when);
            assertEquals(List.of(Event.CANCELLED), notes.stream().map(Note::event).toList());
        }
    }

    @Test void somebodyTookItFirst() {
        chest(at(3, 1, 0), of(OAK_LOG, 4));
        ask("CHEST", 2, 0, false);
        boxes.get(at(3, 1, 0))[0] = of(OAK_LOG, 3);
        finish();
        assertEquals(Map.of("OAK_LOG", 3L), everything());
        assertEquals(new Note(ANA, Event.SHORT, "OAK_LOG", 1), notes.getFirst());
    }

    /** Dos a la vez con materiales para uno: el segundo ya no cuenta con lo que el primero va a sacar. */
    @Test void twoAtOnce() {
        Device other = processor(at(3, 0, -1), 0);
        chest(at(3, 1, 0), of(OAK_LOG, 4));
        Session seen = see();
        Plan first = plan(seen, "CHEST", 2, 0);
        assertEquals(Did.OK, orders.start(ana, terminal, seen, first, false));
        assertEquals(Plan.Verdict.MISSING, plan(see(), "CHEST", 2, 0).verdict());
        assertTrue(orders.free(other));
    }

    @Test void itWasGatheringWhenTheLightsWentOut() {
        chest(at(3, 1, 0), of(OAK_LOG, 64), of(OAK_LOG, 64));
        for (int i = 4; i < 9; i++) chest(at(i, 1, 0), java.util.Collections.nCopies(27, of(OAK_LOG, 64)).toArray(ItemStack[]::new));
        ask("OAK_PLANKS", 10_000, 0, false);
        run(1);
        assertEquals(State.GATHERING, order().state());
        assertEquals(32 * 64, PROCESSOR.held(processor, "OAK_LOG"));
        long all = everything().get("OAK_LOG");
        processor = reload(processor);
        finish();
        assertEquals(Map.of("OAK_LOG", all), everything());
    }

    @Test void itWasWorkingWhenTheLightsWentOut() {
        chest(at(3, 1, 0), of(OAK_LOG, 64));
        ask("CHEST", 9, 0, false);
        run(3);
        processor = reload(processor);
        assertEquals(State.WORKING, order().state());
        assertEquals(10, order().done(0));
        finish();
        assertEquals(9, count(at(3, 1, 0), CHEST));
        assertEquals(Map.of("OAK_LOG", 46L, "CHEST", 9L), everything());
    }

    /** Como vuelve de la base, o de un ítem puesto en otro sitio. */
    private Device reload(Device d) {
        grid.deactivate(d);
        index.remove(d.id);
        Device back = Device.fromRow(d.toRow(), PROCESSOR, STACKS);
        grid.activate(back);
        index.put(back);
        nets.forget();
        return back;
    }

    @Test void anOrderThatMakesNoSenseGivesBackWhatItHolds() {
        chest(at(3, 1, 0));
        nets.forget();
        PROCESSOR.give(processor, of(OAK_LOG, 1), 500);
        processor.data("order", "{\"id\":7");
        finish();
        assertEquals(500, count(at(3, 1, 0), OAK_LOG));
        assertEquals(List.of(), notes);
    }

    // --- Quién y qué ---

    @Test void onlyWithThePermission() {
        chest(at(3, 1, 0), of(OAK_LOG, 4));
        TerminalAccess.set(terminal, ANA, new HashSet<>(Set.of(TerminalAccess.Right.SEE, TerminalAccess.Right.TAKE)));
        assertEquals(Did.NO_PERMISSION, ask("CHEST", 1, 0, false));
        TerminalAccess.set(terminal, ANA, new HashSet<>(Set.of(TerminalAccess.Right.SEE, TerminalAccess.Right.ORDER)));
        assertEquals(Did.OK, ask("CHEST", 1, 0, true));
        assertFalse(order().pocket(), "sin sacar, no va a su inventario");
        enabled = false;
        assertEquals(Did.OFF, ask("CHEST", 1, 0, false));
    }

    @Test void aProtectedChestIsNotTouched() {
        chest(at(3, 1, 0), of(OAK_LOG, 4));
        Session seen = see();
        Plan p = plan(seen, "CHEST", 1, 0);
        closed.add(at(3, 1, 0));
        orders.start(ana, terminal, seen, p, false);
        finish();
        assertEquals(4, count(at(3, 1, 0), OAK_LOG));
        assertEquals(Event.SHORT, notes.getFirst().event());
    }

    @Test void aBrokenTerminalStartsNothing() {
        chest(at(3, 1, 0), of(OAK_LOG, 4));
        Session seen = see();
        Plan p = plan(seen, "CHEST", 1, 0);
        index.remove(terminal.id);
        assertEquals(Did.NO_PERMISSION, orders.start(ana, terminal, seen, p, false));
    }

    @Test void nothingEntersByAPipe() {
        assertEquals(0, processor.inventory.insert(of(OAK_LOG, 1), false));
        assertEquals(0, processor.inventory.insert(STACKS.of("table2", 1), false));
    }
}
