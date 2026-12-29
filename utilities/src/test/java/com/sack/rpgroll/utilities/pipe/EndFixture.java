package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.chest.ChestRepository;
import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.chest.ChestWorld;
import com.sack.rpgroll.utilities.store.DrawerType;
import com.sack.rpgroll.utilities.store.StoreType;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.network.DeviceGrid;
import com.sack.rpgroll.utilities.recipe.RecipeItems;
import com.sack.rpgroll.utilities.world.FakeWorld;
import com.sack.rpgroll.utilities.world.Front;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.mockito.Mockito.mock;

/** Extremos trabajando con cofres de mentira y la red de verdad. Los nombres en mayúsculas son ítems sin modificar. */
class EndFixture {
    static final int EAST = 2;
    static final int WEST = 3;

    final Map<BlockPos, ItemStack[]> boxes = new HashMap<>();
    final Map<BlockPos, ChestWorld.Kind> kinds = new HashMap<>();
    final Map<BlockPos, List<BlockPos>> pairs = new HashMap<>();
    /** Los bloques que ocupa cada contenedor de otro plugin, y su principal: lo que guarda está en {@link #boxes}. */
    final Map<BlockPos, BlockPos> customs = new HashMap<>();
    /** Los cajones: se leen y se tocan por su tipo, como hace la puerta común. */
    final Map<BlockPos, Device> stores = new HashMap<>();
    final List<Device> touched = new ArrayList<>();
    final com.sack.rpgroll.utilities.store.Compacting compacting = new com.sack.rpgroll.utilities.store.Compacting(() -> List.of(
            new com.sack.rpgroll.utilities.store.Compacting.Pair(of(Material.IRON_NUGGET, 1), of(Material.IRON_INGOT, 1), 9),
            new com.sack.rpgroll.utilities.store.Compacting.Pair(of(Material.IRON_INGOT, 1), of(Material.IRON_BLOCK, 1), 9)), STACKS);
    final DrawerType drawer = drawer(1, 2048);
    int halvesAsked;
    /** Cuántas veces se leyó lo de un cajón o una unidad. */
    int storesRead;
    final com.sack.rpgroll.utilities.disk.DiskFixture disks = new com.sack.rpgroll.utilities.disk.DiskFixture(STACKS, d -> { });
    /** Los que se marcaron. */
    final Set<BlockPos> marks = new java.util.HashSet<>();
    final FakeWorld world = new FakeWorld();
    final RecipeItems items = new RecipeItems(id -> Optional.empty(), s -> Optional.empty(), s -> false, m -> STACKS.of(m.name(), 1), STACKS);
    final ChestStore chests = new ChestStore(new ChestWorld() {
        @Override public boolean loaded(ChunkKey k) { return true; }
        @Override public boolean autosaves(String w) { return true; }
        @Override public Kind kind(BlockPos p) { return kinds.getOrDefault(p, boxes.containsKey(p) || customs.containsKey(p) || stores.containsKey(p) ? Kind.CHEST : Kind.NONE); }
        @Override public List<BlockPos> halves(BlockPos p) { halvesAsked++; return stores.containsKey(p) ? List.of(p) : customs.containsKey(p) ? List.of(customs.get(p)) : pairs.getOrDefault(p, List.of(p)); }
        @Override public ItemStack[] read(BlockPos half) {
            Device d = stores.get(half);
            if (d == null) return boxes.get(half).clone();
            storesRead++;
            StoreType t = (StoreType) d.type;
            ItemStack[] out = new ItemStack[t.slots(d)];
            for (int i = 0; i < out.length; i++) if (t.amount(d, i) > 0) out[i] = STACKS.withAmount(t.item(d, i), (int) t.amount(d, i));
            return out;
        }
        @Override public boolean marks(BlockPos half) { return !stores.containsKey(half); }
        @Override public void write(BlockPos half, int slot, ItemStack s) { boxes.get(half)[slot] = s; }
        @Override public String mark(BlockPos half) { return null; }
        @Override public void mark(BlockPos half, String s) { marks.add(half); }
        @Override public Set<BlockPos> marked(ChunkKey k) { return Set.of(); }
        @Override public void marked(ChunkKey k, Set<BlockPos> all) { }
        @Override public boolean custom(BlockPos p) { return customs.containsKey(p) || stores.containsKey(p); }
        /** Un solo hueco sin tope. */
        @Override public int push(BlockPos p, ItemStack s, boolean simulate) {
            Device d = stores.get(p);
            if (d != null) return ((StoreType) d.type).insert(d, s, simulate);
            ItemStack[] t = boxes.get(p);
            boolean empty = STACKS.empty(t[0]);
            if (!empty && !STACKS.similar(t[0], s)) return 0;
            if (!simulate) t[0] = STACKS.withAmount(s, s.getAmount() + (empty ? 0 : t[0].getAmount()));
            return s.getAmount();
        }
        @Override public int pull(BlockPos p, int slot, int n) {
            Device d = stores.get(p);
            if (d != null) return ((StoreType) d.type).take(d, slot, n);
            ItemStack[] t = boxes.get(p);
            t[slot] = STACKS.withAmount(t[slot], t[slot].getAmount() - n);
            return n;
        }
        @Override public void drop(BlockPos at, ItemStack s) { throw new AssertionError("al suelo"); }
    }, mock(ChestRepository.class), STACKS, Runnable::run, () -> { }, mock(AuditLog.class), () -> 0, Set.of());
    final DeviceGrid grid = new DeviceGrid(Pipes::part, Pipes::closed);
    final List<List<Device>> moved = new ArrayList<>();
    final Set<Device> erased = new java.util.HashSet<>();
    final Map<String, Integer> flow = new HashMap<>();
    final PipeRoutes[] routing = new PipeRoutes[1];
    final ChestPermit permit = new ChestPermit(world, chests::halves);
    final EndWork work = new EndWork(chests, () -> routing[0], permit, world, () -> items, STACKS, d -> !erased.contains(d), (d, n, out) -> flow.merge((out ? "sale " : "entra ") + d.type.id(), n, Integer::sum));

    EndFixture() {
        routing[0] = new PipeRoutes(grid, (a, b) -> a.owner.equals(b.owner), (a, b) -> moved.add(List.of(a, b)), work::target, STACKS, crossings(world, () -> world.now));
        for (int cx = -1; cx <= 2; cx++) for (int cz = -1; cz <= 0; cz++) chests.onChunk(new ChunkKey("w", cx, cz), false);
    }

    DrawerType drawer(int bins, long capacity) {
        return new DrawerType(TestBlocks.def("cajon", "{type: drawer, tier: 1, bins: " + bins + ", capacity: " + capacity + "}"),
                () -> BlockLook.of("cajon"), STACKS, compacting, touched::add);
    }

    /** Un cajón con eso ya dentro. */
    Device drawer(BlockPos p, Material m, int n) {
        Device d = device(drawer, p, OWNER);
        d.bins.add(0, STACKS.of(m.name(), 1), n, false);
        stores.put(p, d);
        grid.activate(d);
        return d;
    }

    /** Una unidad con esos discos, encendida. */
    Device drive(BlockPos p, String... with) {
        Device d = disks.drive(p, OWNER, with);
        stores.put(p, d);
        grid.activate(d);
        return d;
    }

    static ItemStack of(Material m, int n) { return STACKS.of(m.name(), n); }

    void chest(BlockPos p, ItemStack... has) { boxes.put(p, Arrays.copyOf(has, 27)); }

    int count(BlockPos p, Material m) { return chests.count(p, s -> STACKS.kind(s).split("#")[0].equals(m.name())); }

    /** Un extremo en {@code (x, 0, 0)} mirando a esa cara, ya con permiso. */
    Device end(String type, int x, int face) { return end(type, at(x, 0, 0), face); }

    Device end(String type, BlockPos p, int face) {
        Device d = device(PipeFixture.end(type, work::tick), p, OWNER);
        Front.set(d, face);
        grid.activate(d);
        permit.ask(d);
        return d;
    }

    void tubes(int from, int to) {
        for (int x = from; x <= to; x++) grid.activate(device(PIPE, x, 0, 0));
    }

    /** Diez ticks. */
    void tick(Device... all) {
        for (Device d : all) d.type.tick(d, 10);
        world.now += 10;
    }
}
