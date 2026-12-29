package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.api.EnergySpec;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.block.BlockLook;
import com.sack.rpgroll.utilities.block.TestBlocks;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.energy.EnergyConfig;
import com.sack.rpgroll.utilities.index.ChunkLoads;
import com.sack.rpgroll.utilities.index.FarFetch;
import com.sack.rpgroll.utilities.index.Session;
import com.sack.rpgroll.utilities.index.Stock;
import com.sack.rpgroll.utilities.index.TerminalAccess;
import com.sack.rpgroll.utilities.machine.Crafting;
import com.sack.rpgroll.utilities.order.Orders;
import com.sack.rpgroll.utilities.order.Plan;
import com.sack.rpgroll.utilities.order.Planner;
import com.sack.rpgroll.utilities.order.ProcessorType;
import com.sack.rpgroll.utilities.order.Way;
import com.sack.rpgroll.utilities.order.Ways;
import com.sack.rpgroll.utilities.store.PlayerSaves;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.bukkit.Material.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/** Un pedido cuyo hierro está en un cofre sin cargar. */
class FarOrdersTest extends FarFixture implements ChunkLoads {
    static final Way BLOCK = OrdersTest.craft("minecraft:iron_block", "IRON_BLOCK", 1, List.of(0, 0, 0, 0, 0, 0, 0, 0, 0), OrdersTest.need(9, "IRON_INGOT"));

    final Set<ChunkKey> held = new HashSet<>();
    final CompletableFuture<Void> loading = new CompletableFuture<>();
    final Set<BlockPos> closed = new HashSet<>();
    final List<Orders.Note> notes = new ArrayList<>();
    final Player ana = OrdersTest.player(new ItemStack[36]);
    boolean online = true;
    final AuditLog audit = mock(AuditLog.class);
    final TerminalAccess rights = rights((p, at) -> !closed.contains(at));
    final Orders[] orders = new Orders[1];
    final ProcessorType PROCESSOR = new ProcessorType(TestBlocks.def("crafting_processor", "{type: crafting_processor, tier: 4}"), EnergyConfig.DEFAULTS,
            () -> BlockLook.of("crafting_processor"), STACKS, items::exactKey, s -> 0, (d, n) -> orders[0].tick(d, n));
    Device processor;
    FarFetch fetch;

    @Override public boolean exists(String world) { return true; }
    @Override public CompletableFuture<Void> hold(ChunkKey k) {
        held.add(k);
        return unloaded.contains(k) ? loading : CompletableFuture.completedFuture(null);
    }
    @Override public void release(ChunkKey k) { held.remove(k); }

    @BeforeEach void ready() {
        PlayerSaves saves = new PlayerSaves(() -> { }, audit, STACKS::kind);
        fetch = new FarFetch(this, null, memory, nets, chests, k -> !unloaded.contains(k), (p, d) -> true, () -> millis);
        orders[0] = new Orders(new Orders.Tools(() -> new Orders.Rules(true, 10, 50), () -> new Ways(List.of(BLOCK)), () -> items, items::exactKey, STACKS::kind,
                new Crafting.Cached(grid -> Optional.of(new Crafting.Result("minecraft", STACKS.of("IRON_BLOCK", 1), List.of()))), STACKS, nets, chests, () -> fetch,
                rights, world, (a, b) -> a.owner.equals(b.owner), index::at, id -> online ? ana : null, (who, d) -> null, saves, d -> { }, audit, notes::add,
                index::byId, at -> !unloaded.contains(at.chunk()), at -> false, () -> millis, () -> true));
        processor = put(PROCESSOR, at(2, 0, -1));
        EnergySpec.setStored(processor, 100_000);
        look(indexer);
        unload(far);
        nets.forget();
    }

    private Orders.Did ask(long n) {
        Session s = new Session(true, indexer, new Stock(STACKS, STACKS::kind, STACKS::kind), nets, chests, at -> true, STACKS, () -> 0, memory);
        for (int i = 0; i < 3; i++) {
            s.step(Long.MAX_VALUE);
            db.submit(c -> null).join();
            main.drain();
        }
        assertEquals(70, s.stock().keys(items::exactKey).get("IRON_INGOT"));
        Plan p = new Planner(new Ways(List.of(BLOCK)), 1_000, Long.MAX_VALUE, () -> 0).plan(new Planner.Ask("IRON_BLOCK", n, s.stock().keys(items::exactKey), Map.of(), w -> true, Map.of(), Set.of()));
        return orders[0].start(ana, indexer, s, p, false);
    }

    private void run(int n) {
        for (int i = 0; i < n; i++) {
            fetch.tick();
            PROCESSOR.tick(processor, 10);
        }
    }

    private void arrive() {
        load(far);
        loading.complete(null);
    }

    @Test void itIsLoadedTakenAndLetGo() {
        assertEquals(Orders.Did.OK, ask(7));
        run(2);
        assertEquals(Set.of(new ChunkKey("w", 0, 0), new ChunkKey("w", 1, 0)), held);
        arrive();
        run(3);
        assertEquals(7, count(far, IRON_INGOT));
        assertEquals(63, PROCESSOR.held(processor, "IRON_INGOT") + 9 * PROCESSOR.held(processor, "IRON_BLOCK") + 9 * count(near, IRON_BLOCK));
        assertFalse(held.isEmpty(), "hasta que esté guardado");
        chests.saved(chests.take());
        processor.clearChanged();
        for (int i = 0; i < 500 && !orders[0].free(processor); i++) run(1);
        processor.clearChanged();
        run(1);
        assertEquals(7, count(near, IRON_BLOCK) + count(far, IRON_BLOCK));
        assertEquals(Set.of(), held);
    }

    @Test void somebodyEmptiedItBefore() {
        ask(7);
        run(1);
        boxes.get(far)[0] = null;
        arrive();
        chests.saved(chests.take());
        for (int i = 0; i < 500 && !orders[0].free(processor); i++) {
            processor.clearChanged();
            run(1);
        }
        assertEquals(6, count(near, IRON_INGOT) + count(far, IRON_INGOT));
        assertEquals(new Orders.Note(OrdersTest.ANA, Orders.Event.SHORT, "IRON_INGOT", 57), notes.getFirst());
    }

    @Test void cancelledWhileItLoads() {
        ask(7);
        run(1);
        orders[0].cancel(processor, "Ana");
        run(20);
        assertEquals(Set.of(), held);
        assertTrue(orders[0].free(processor));
        arrive();
        run(3);
        assertEquals(70, count(far, IRON_INGOT));
    }

    /** Con quien lo pidió fuera no hay a quién preguntar por un cofre que acaba de cargar. */
    @Test void ifTheyLeaveAChestJustLoadedIsNotOpened() {
        ask(7);
        run(1);
        online = false;
        arrive();
        for (int i = 0; i < 500 && !orders[0].free(processor); i++) run(1);
        assertEquals(70, count(far, IRON_INGOT));
    }
}
