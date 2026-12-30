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
import com.sack.rpgroll.utilities.order.Asks;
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

/** Un procesador, su terminal y su red, con Ana delante. Las claves son los nombres de las pilas. */
abstract class OrdersFixture extends IndexerFixture {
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
    /** Si Storage está. */
    boolean storage = true;
    int batteries;
    /** La hora, en milisegundos. */
    long clock = 1_000_000;
    /** Los chunks sin cargar. */
    final Set<com.sack.rpgroll.utilities.device.ChunkKey> asleep = new HashSet<>();
    /** Donde hay algo de una expansión que no está. */
    final Set<com.sack.rpgroll.utilities.device.BlockPos> dormant = new HashSet<>();
    String wrong;
    final com.sack.rpgroll.utilities.recipe.RecipeItems items = new com.sack.rpgroll.utilities.recipe.RecipeItems(
            id -> Optional.of(STACKS.of(id.equals("battery") ? "battery#" + batteries++ : id, 1)), s -> Optional.of(STACKS.kind(s)).filter(k -> k.startsWith("upgrade_")), s -> STACKS.kind(s).startsWith("battery"),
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
            new PlayerSaves(() -> { }, audit, STACKS::kind), saved::add, audit, notes::add,
            index::byId, at -> !asleep.contains(at.chunk()), dormant::contains, () -> clock, () -> storage));
    final ProcessorType PROCESSOR = new ProcessorType(TestBlocks.def("crafting_processor", "{type: crafting_processor, tier: 4}"), EnergyConfig.DEFAULTS,
            () -> BlockLook.of("crafting_processor"), STACKS, this::key, s -> STACKS.kind(s).startsWith("table") ? STACKS.kind(s).charAt(5) - '0' : 0, orders::tick);
    final Device terminal = put(TERMINAL, at(1, 0, -1));
    Device processor;

    String key(ItemStack s) { return STACKS.kind(s).startsWith("battery") ? "battery" : items.exactKey(s); }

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

    Device processor(BlockPos p, int table) {
        Device d = put(PROCESSOR, p);
        if (table > 0) d.inventory.set(ProcessorType.TABLE, STACKS.of("table" + table, 1));
        EnergySpec.setStored(d, PROCESSOR.energy().capacity());
        return d;
    }

    Session see() {
        nets.forget();
        Session s = new Session(false, terminal, new Stock(STACKS, STACKS::kind, STACKS::kind), nets, chests, at -> rights.reaches(ana, terminal, at), STACKS, () -> 0, null);
        s.step(Long.MAX_VALUE);
        return s;
    }

    Plan plan(Session seen, String key, long n, int table) {
        Map<String, Long> stock = seen.stock().keys(items::exactKey);
        orders.claimed(terminal).forEach((k, c) -> stock.merge(k, -c, Long::sum));
        return new Planner(new Ways(recipes), 100_000, Long.MAX_VALUE, () -> 0).plan(new Planner.Ask(key, n, stock, Map.of(), w -> w.kind() == Way.Kind.MACHINE ? orders.stations(terminal).contains(w.station()) : w.tier() <= table, Map.of(), Set.of()));
    }

    Did ask(String key, long n, int table, boolean pocket) {
        Session seen = see();
        return orders.start(ana, terminal, seen, plan(seen, key, n, table), pocket);
    }

    /** El plan de lo que falta, como lo enseña el menú. */
    Plan missing() {
        Plan[] out = new Plan[1];
        new Asks(() -> new Ways(recipes), orders, this::key, () -> new Asks.Limits(100_000, Long.MAX_VALUE), Runnable::run, Runnable::run)
                .again(ana, terminal, see(), processor, order(), (p, had) -> out[0] = p);
        return out[0];
    }

    Did again() {
        Plan p = missing();
        return orders.again(ana, terminal, see(), processor, order(), p);
    }

    void run(int times) {
        for (int i = 0; i < times; i++) {
            PROCESSOR.tick(processor, 10);
            written();
        }
    }

    /** Lo que se guardaría ahora es lo que hay: un corte en cualquier vuelta no cambia la cuenta. */
    void written() { orders.of(processor).ifPresent(o -> assertEquals(o.write(), processor.data("order"))); }

    /** Hasta que acabe: mirar dónde guardar puede llevarle varias vueltas si el equipo va lento. */
    void finish() {
        for (int i = 0; i < 2_000 && !orders.free(processor); i++) run(1);
        assertTrue(orders.free(processor), () -> order().state() + " " + order().why());
    }

    void until(Why why) {
        for (int i = 0; i < 2_000 && order().why() != why; i++) run(1);
        assertEquals(why, order().why());
    }

    Order order() { return orders.of(processor).orElseThrow(); }

    int carried(String kind) {
        int n = 0;
        for (ItemStack s : mine) if (!STACKS.empty(s) && STACKS.kind(s).equals(kind)) n += s.getAmount();
        return n;
    }

    /** Todo lo que hay, esté donde esté. */
    Map<String, Long> everything() {
        Map<String, Long> out = new HashMap<>();
        boxes.values().forEach(b -> { for (ItemStack s : b) if (!STACKS.empty(s)) out.merge(STACKS.kind(s), (long) s.getAmount(), Long::sum); });
        for (int i = 0; i < ProcessorType.KINDS; i++) if (processor.bins.amount(i) > 0) out.merge(STACKS.kind(processor.bins.item(i)), processor.bins.amount(i), Long::sum);
        for (ItemStack s : mine) if (!STACKS.empty(s)) out.merge(STACKS.kind(s), (long) s.getAmount(), Long::sum);
        return out;
    }
}
