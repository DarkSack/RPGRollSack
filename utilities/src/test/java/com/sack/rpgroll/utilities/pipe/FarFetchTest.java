package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.index.ChunkLoads;
import com.sack.rpgroll.utilities.index.FarChests.Far;
import com.sack.rpgroll.utilities.index.FarFetch;
import com.sack.rpgroll.utilities.index.FarFetch.Result;
import com.sack.rpgroll.utilities.index.FarFetch.Why;
import com.sack.rpgroll.utilities.index.Withdraw;
import org.bukkit.Material;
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
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.bukkit.Material.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/** Sacar de un cofre cuyo chunk no está cargado. */
class FarFetchTest extends FarFixture implements ChunkLoads {
    final ChunkKey zero = new ChunkKey("w", 0, 0);
    final ChunkKey one = new ChunkKey("w", 1, 0);
    final Map<ChunkKey, CompletableFuture<Void>> loading = new HashMap<>();
    /** Los que están retenidos; uno dos veces o suelto sin retener es un fallo. */
    final Set<ChunkKey> held = new HashSet<>();
    final List<ChunkKey> releases = new ArrayList<>();
    final Set<BlockPos> closed = new HashSet<>();
    final Set<Player> gone = new HashSet<>();
    final List<Result> results = new ArrayList<>();
    final ItemStack[] mine = new ItemStack[36];
    final Player player = player(mine);
    Withdraw withdraw;
    FarFetch fetch;

    @Override public boolean exists(String world) { return world.equals("w"); }

    @Override public CompletableFuture<Void> hold(ChunkKey k) {
        assertTrue(held.add(k), "dos veces " + k);
        return loading.computeIfAbsent(k, x -> unloaded.contains(k) ? new CompletableFuture<>() : CompletableFuture.completedFuture(null));
    }

    @Override public void release(ChunkKey k) {
        assertTrue(held.remove(k), "sin retener " + k);
        releases.add(k);
    }

    private final com.sack.rpgroll.utilities.store.PlayerSaves saves =
            new com.sack.rpgroll.utilities.store.PlayerSaves(() -> { }, mock(AuditLog.class), STACKS::kind);

    @BeforeEach void far() {
        withdraw = new Withdraw(nets, chests, rights((p, at) -> !closed.contains(at)), STACKS, STACKS::kind, mock(AuditLog.class), saves);
        fetch = new FarFetch(this, withdraw, memory, nets, chests, k -> !unloaded.contains(k), (p, d) -> !gone.contains(p) && index.byId(d.id).isPresent(),
                () -> millis);
        look(indexer);
        unload(far);
        nets.forget();
    }

    private static Player player(ItemStack[] slots) {
        Player p = mock(Player.class);
        PlayerInventory inv = mock(PlayerInventory.class);
        when(inv.getStorageContents()).thenAnswer(i -> slots.clone());
        doAnswer(i -> slots[i.<Integer>getArgument(0)] = i.getArgument(1)).when(inv).setItem(anyInt(), any());
        when(p.getInventory()).thenReturn(inv);
        when(p.getName()).thenReturn("Sack");
        when(p.isConnected()).thenReturn(true);
        return p;
    }

    private Far farOne() { return new Far(far, List.of(zero, one), 0); }

    private void ask(Player p, Material m, int n, Far... from) { fetch.fetch(p, indexer, List.of(from), of(m, 1), n, results::add); }

    /** El servidor acaba de cargar ese chunk. */
    private void arrive() {
        load(far);
        loading.get(one).complete(null);
        db.submit(c -> null).join();
        main.drain();
    }

    /** La base confirma lo movido y se guarda al jugador. */
    private void saved() {
        chests.saved(chests.take());
        saves.second();
    }

    private int has(Material m) {
        int n = 0;
        for (ItemStack s : mine) if (!STACKS.empty(s) && STACKS.kind(s).equals(m.name())) n += s.getAmount();
        return n;
    }

    private Map<BlockPos, com.sack.rpgroll.utilities.index.FarRepository.Photo> photos() { return repo.photos(Set.of(far)).join(); }

    @Test void theWayIsLoadedAndLeftAsItWas() {
        ask(player, IRON_INGOT, 64, farOne());
        assertEquals(Set.of(zero, one), held);
        fetch.tick();
        assertEquals(List.of(), results);
        arrive();
        fetch.tick();
        assertEquals(List.of(new Result(64, Why.OK)), results);
        assertEquals(64, has(IRON_INGOT));
        assertEquals(6, count(far, IRON_INGOT));
        assertEquals(List.of(6, 1), photos().get(far).contents().stream().map(ItemStack::getAmount).toList(), "lo recordado, al día");
        fetch.tick();
        assertEquals(Set.of(zero, one), held, "ni la base ni el jugador están guardados");
        chests.saved(chests.take());
        fetch.tick();
        assertEquals(Set.of(zero, one), held, "falta el jugador");
        saves.second();
        fetch.tick();
        assertEquals(Set.of(), held);
        assertEquals(2, releases.size());
        fetch.tick();
        assertEquals(2, releases.size());
    }

    private Result failed() {
        fetch.tick();
        assertEquals(Set.of(), held);
        assertEquals(0, has(IRON_INGOT));
        assertEquals(1, results.size());
        return results.getFirst();
    }

    @Test void tooFarOrNowhere() {
        List<ChunkKey> way = new ArrayList<>();
        for (int i = 0; i < 65; i++) way.add(new ChunkKey("w", i, 0));
        ask(player, IRON_INGOT, 1, new Far(far, way, 0));
        assertEquals(new Result(0, Why.TOO_FAR), failed());
        results.clear();
        ask(player, IRON_INGOT, 1, new Far(far, List.of(zero, new ChunkKey("borrado", 0, 0)), 0));
        assertEquals(new Result(0, Why.NO_WORLD), failed());
        assertEquals(List.of(), releases, "ni se llegó a cargar nada");
    }

    @Test void tenSecondsAtMost() {
        ask(player, IRON_INGOT, 1, farOne());
        millis += 9_900;
        fetch.tick();
        assertEquals(List.of(), results);
        millis += 100;
        assertEquals(new Result(0, Why.LATE), failed());
        assertEquals(Set.of(near, far), memory.known(indexer));
    }

    @Test void oneNoLongerJoinedIsForgotten() {
        ask(player, IRON_INGOT, 1, farOne());
        arrive();
        grid.deactivate(grid.at(at(18, 0, 0)));
        fetch.tick();
        assertEquals(List.of(), results, "puede faltar una tubería por aparecer");
        millis += 1_000;
        assertEquals(new Result(0, Why.CUT), failed());
        assertEquals(70, count(far, IRON_INGOT));
        assertEquals(Set.of(near), memory.known(indexer));
    }

    @Test void theProtectionsSayNo() {
        closed.add(far);
        ask(player, IRON_INGOT, 1, farOne());
        arrive();
        assertEquals(new Result(0, Why.NO_PERMISSION), failed());
        assertEquals(70, count(far, IRON_INGOT));
    }

    /** Alguien se lo llevó mientras estaba lejos: se dice y lo recordado se pone al día. */
    @Test void itIsNoLongerThere() {
        boxes.get(far)[0] = null;
        boxes.get(far)[2] = null;
        ask(player, IRON_INGOT, 1, farOne());
        arrive();
        assertEquals(new Result(0, Why.GONE), failed());
        assertEquals(1, photos().get(far).contents().size());
    }

    @Test void thereIsNoRoom() {
        for (int i = 0; i < 36; i++) mine[i] = of(STONE, 64);
        ask(player, IRON_INGOT, 1, farOne());
        assertEquals(new Result(0, Why.FULL), failed());
        assertEquals(List.of(), releases, "ni se llegó a cargar nada");
        assertEquals(70, count(far, IRON_INGOT));
    }

    @Test void thePlayerLeavesOrTheIndexerIsBroken() {
        ask(player, IRON_INGOT, 1, farOne());
        gone.add(player);
        assertEquals(new Result(0, Why.LEFT), failed());
        results.clear();
        gone.clear();
        ask(player, IRON_INGOT, 1, farOne());
        index.remove(indexer.id);
        assertEquals(new Result(0, Why.LEFT), failed());
        assertEquals(70, count(far, IRON_INGOT));
    }

    @Test void oneEachAndFourInAll() {
        ItemStack[] other = new ItemStack[36];
        ask(player, IRON_INGOT, 1, farOne());
        ask(player, IRON_INGOT, 1, farOne());
        assertEquals(List.of(new Result(0, Why.BUSY)), results);
        for (int i = 0; i < 3; i++) ask(player(other), IRON_INGOT, 1, farOne());
        assertEquals(1, results.size());
        ask(player(other), IRON_INGOT, 1, farOne());
        assertEquals(2, results.size());
        assertEquals(Set.of(zero, one), held, "los mismos chunks, una vez");
        arrive();
        gone.add(player);
        fetch.tick();
        assertEquals(Set.of(zero, one), held, "los demás los siguen usando");
        saved();
        fetch.tick();
        assertEquals(Set.of(), held);
        assertEquals(2, releases.size());
        gone.clear();
        ask(player, IRON_INGOT, 1, farOne());
        assertEquals(6, results.size(), "ya hay sitio");
    }

    /** Uno detrás de otro; lo que falte se dice. */
    @Test void severalChests() {
        BlockPos second = at(19, 1, 0);
        chest(second, of(IRON_INGOT, 5));
        Far other = new Far(second, List.of(zero, one), 0);
        ask(player, IRON_INGOT, 100, farOne(), other);
        arrive();
        for (int i = 0; i < 3; i++) fetch.tick();
        assertEquals(List.of(new Result(75, Why.GONE)), results);
        assertEquals(75, has(IRON_INGOT));
        saved();
        fetch.tick();
        assertEquals(Set.of(), held);
        results.clear();
        chest(second, of(IRON_INGOT, 5));
        ask(player, IRON_INGOT, Integer.MAX_VALUE, farOne(), other);
        for (int i = 0; i < 3; i++) fetch.tick();
        assertEquals(List.of(new Result(5, Why.OK)), results, "todo lo que haya");
    }

    @Test void stoppingTheServerLetsThemGo() {
        ask(player, IRON_INGOT, 1, farOne());
        fetch.stop();
        assertEquals(Set.of(), held);
        fetch.tick();
        assertEquals(2, releases.size());
    }
}
