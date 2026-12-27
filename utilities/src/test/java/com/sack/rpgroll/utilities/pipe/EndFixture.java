package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.chest.ChestRepository;
import com.sack.rpgroll.utilities.chest.ChestStore;
import com.sack.rpgroll.utilities.chest.ChestWorld;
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
    int halvesAsked;
    /** Los que se marcaron. */
    final Set<BlockPos> marks = new java.util.HashSet<>();
    final FakeWorld world = new FakeWorld();
    final RecipeItems items = new RecipeItems(id -> Optional.empty(), s -> Optional.empty(), s -> false, m -> STACKS.of(m.name(), 1), STACKS);
    final ChestStore chests = new ChestStore(new ChestWorld() {
        @Override public boolean loaded(ChunkKey k) { return true; }
        @Override public boolean autosaves(String w) { return true; }
        @Override public Kind kind(BlockPos p) { return kinds.getOrDefault(p, boxes.containsKey(p) || customs.containsKey(p) ? Kind.CHEST : Kind.NONE); }
        @Override public List<BlockPos> halves(BlockPos p) { halvesAsked++; return customs.containsKey(p) ? List.of(customs.get(p)) : pairs.getOrDefault(p, List.of(p)); }
        @Override public ItemStack[] read(BlockPos half) { return boxes.get(half).clone(); }
        @Override public void write(BlockPos half, int slot, ItemStack s) { boxes.get(half)[slot] = s; }
        @Override public String mark(BlockPos half) { return null; }
        @Override public void mark(BlockPos half, String s) { marks.add(half); }
        @Override public Set<BlockPos> marked(ChunkKey k) { return Set.of(); }
        @Override public void marked(ChunkKey k, Set<BlockPos> all) { }
        @Override public boolean custom(BlockPos p) { return customs.containsKey(p); }
        /** Un solo hueco sin tope. */
        @Override public int push(BlockPos p, ItemStack s, boolean simulate) {
            ItemStack[] t = boxes.get(p);
            boolean empty = STACKS.empty(t[0]);
            if (!empty && !STACKS.similar(t[0], s)) return 0;
            if (!simulate) t[0] = STACKS.withAmount(s, s.getAmount() + (empty ? 0 : t[0].getAmount()));
            return s.getAmount();
        }
        @Override public int pull(BlockPos p, int slot, int n) {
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
