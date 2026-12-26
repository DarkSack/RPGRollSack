package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.MainQueue;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceRepository;
import com.sack.rpgroll.utilities.device.DeviceRow;
import com.sack.rpgroll.utilities.index.FarChests;
import com.sack.rpgroll.utilities.index.FarChests.Far;
import com.sack.rpgroll.utilities.index.FarRepository;
import com.sack.rpgroll.utilities.index.Session;
import com.sack.rpgroll.utilities.index.Stock;
import com.sack.rpgroll.utilities.storage.CoreMigrations;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.logging.Logger;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.bukkit.Material.*;
import static org.junit.jupiter.api.Assertions.*;

/** Lo que se recuerda de los cofres cuyo chunk no está cargado. */
class FarChestsTest extends IndexerFixture {
    @TempDir Path dir;
    final MainQueue main = new MainQueue(Logger.getAnonymousLogger());
    final Set<ChunkKey> unloaded = new HashSet<>();
    /** En el chunk (0, 0), con el indexador; y en el (1, 0). */
    final BlockPos near = at(1, 1, 0);
    final BlockPos far = at(20, 1, 0);
    long millis = 1_000_000;
    Database db;
    FarRepository repo;
    FarChests memory;

    @BeforeEach void open() throws Exception {
        db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "", Logger.getAnonymousLogger(), List.of(new CoreMigrations()));
        row(indexer.id);
        repo = new FarRepository(db, STACKS);
        start();
        for (int x = 1; x <= 20; x++) put(PIPE, at(x, 0, 0));
        chest(near, of(STONE, 5));
        chest(far, of(IRON_INGOT, 64), null, of(IRON_INGOT, 6), of(DIRT, 1));
        nets.forget();
    }

    @AfterEach void close() { db.close(); }

    private void row(UUID id) {
        new DeviceRepository(db).insert(new DeviceRow(id, "indexer", new BlockPos("w", id.hashCode(), 0, 0), OWNER, "PRIVATE", DeviceState.OFF, "{}",
                false, Map.of())).join();
    }

    private void start() {
        memory = new FarChests(repo, repo.links().join(), nets, chests, STACKS, STACKS::kind, k -> !unloaded.contains(k), main, () -> millis);
        chests.leaving(memory::onUnload, memory::onBoxUnload);
    }

    private void unload(BlockPos p) {
        chests.onUnload(p.chunk());
        unloaded.add(p.chunk());
        for (int x = 16; x <= 20; x++) grid.deactivate(grid.at(at(x, 0, 0)));
    }

    private void load(BlockPos p) {
        unloaded.remove(p.chunk());
        chests.onChunk(p.chunk(), false);
        for (int x = 16; x <= 20; x++) put(PIPE, at(x, 0, 0));
        nets.forget();
    }

    private void look(Device d) {
        millis += 5_000;
        memory.tick(d);
    }

    private Map<Far, List<ItemStack>> ask(Device d) {
        var asked = memory.of(d, new HashSet<>(nets.of(d).stream().map(NetChests.Found::chest).toList()));
        db.submit(c -> null).join();
        main.drain();
        return asked.getNow(null);
    }

    private List<String> remembered(Device d) {
        TreeMap<Integer, String> out = new TreeMap<>();
        ask(d).forEach((f, has) -> out.put(f.chest().x(), f.chest().x() + "@" + f.seenAt() + has.stream().map(s -> " " + s.getAmount() + " " + STACKS.kind(s)).sorted()
                .reduce("", String::concat)));
        return List.copyOf(out.values());
    }

    @Test void whatItHadWhenItsChunkWasUnloaded() {
        look(indexer);
        assertEquals(List.of(), remembered(indexer));
        unload(far);
        assertEquals(List.of("20@1005000 1 DIRT 70 IRON_INGOT"), remembered(indexer));
        assertEquals(List.of(new ChunkKey("w", 0, 0), new ChunkKey("w", 1, 0)), ask(indexer).keySet().iterator().next().path());
        start();                                        // y tras reiniciar
        assertEquals(List.of("20@1005000 1 DIRT 70 IRON_INGOT"), remembered(indexer));
    }

    /** Con el indexador lejos alguien lo cambia: al descargarse se apunta lo nuevo, aunque nadie mirara. */
    @Test void whatSomeoneChangedWithTheIndexerAway() {
        look(indexer);
        unload(far);
        load(far);
        grid.deactivate(indexer);
        boxes.get(far)[0] = of(GOLD_INGOT, 2);
        unload(far);
        grid.activate(indexer);
        assertEquals(List.of("20@1005000 1 DIRT 2 GOLD_INGOT 6 IRON_INGOT"), remembered(indexer));
    }

    @Test void oneThatBelongsToNoIndexerIsNotKept() {
        BlockPos loose = at(25, 5, 5);
        chest(loose, of(STONE, 1));
        look(indexer);
        unload(far);
        db.submit(c -> null).join();
        assertEquals(Set.of(far), repo.photos(Set.of(loose, far, near)).join().keySet());
    }

    /** Uno doble con una mitad en cada chunk: se apunta con el primero que se va, aún entero. */
    @Test void aDoubleOneBetweenTwoChunks() {
        BlockPos left = at(15, 1, 0);
        BlockPos right = at(16, 1, 0);
        pairs.put(left, List.of(left, right));
        pairs.put(right, List.of(left, right));
        chest(left, of(SAND, 3));
        chest(right, of(SAND, 4));
        nets.forget();
        look(indexer);
        unload(right);
        assertTrue(remembered(indexer).getFirst().endsWith(" 7 SAND"), remembered(indexer).toString());
    }

    @Test void oneThatIsNoLongerJoinedIsForgottenOnlyIfItIsThereToSee() {
        look(indexer);
        assertEquals(Set.of(near, far), memory.known(indexer));
        unload(far);
        look(indexer);
        look(indexer);
        assertEquals(Set.of(near, far), memory.known(indexer), "sin cargar no se sabe");
        load(far);
        grid.deactivate(grid.at(at(18, 0, 0)));
        look(indexer);
        assertEquals(Set.of(near, far), memory.known(indexer), "recién cargado puede faltarle algo por aparecer");
        look(indexer);
        assertEquals(Set.of(near), memory.known(indexer));
        db.submit(c -> null).join();
        assertEquals(Map.of(), repo.photos(Set.of(far)).join());
        assertEquals(Set.of(near), repo.links().join().get(indexer.id).keySet());
    }

    @Test void breakingTheIndexerForgetsWhatNoOtherSees() {
        Device second = put(INDEXER, at(1, -1, 0));
        row(second.id);
        look(indexer);
        look(second);
        unload(far);
        memory.removed(indexer.id);
        assertEquals(Set.of(), memory.known(indexer));
        assertEquals(1, remembered(second).size());
        memory.removed(second.id);
        db.submit(c -> null).join();
        assertEquals(Map.of(), repo.photos(Set.of(far)).join());
        assertEquals(Map.of(), repo.links().join());
    }

    @Test void stoppingTheServerKeepsTheLoadedOnesToo() {
        look(indexer);
        memory.stop();
        db.submit(c -> null).join();
        assertEquals(Set.of(near, far), repo.photos(Set.of(near, far)).join().keySet());
    }

    /** Los de otros plugins se van por su cuenta, no con su chunk. */
    @Test void aCustomOneIsKeptWhenItSaysItLeaves() {
        customs.put(far, far);
        chests.onBox(far);
        nets.forget();
        look(indexer);
        chests.onBoxUnload(far);
        unload(far);
        customs.remove(far);
        assertEquals(1, remembered(indexer).size());
    }

    /** Con todo quieto no se vuelve a recorrer la red, y no se escribe nada. */
    @Test void withNothingNewItDoesNothing() {
        look(indexer);
        db.submit(c -> null).join();
        db.close();                                     // cualquier escritura fallaría
        for (int i = 0; i < 5; i++) look(indexer);
        assertEquals(Set.of(near, far), memory.known(indexer));
    }

    /** Con partes de la red cargadas por turnos, lo recordado tampoco pasa del máximo. */
    @Test void itRemembersNoMoreThanItCanShow() {
        max = 1;
        look(indexer);
        assertEquals(Set.of(near), memory.known(indexer));
        unload(near);
        max = 1;
        assertEquals(Set.of(near), memory.known(indexer));
    }

    /** Uno por tick y cada uno cada cinco segundos. */
    @Test void theyTakeTurns() {
        Device second = put(INDEXER, at(1, -1, 0));
        row(second.id);
        memory.arrived(indexer);
        memory.arrived(second);
        memory.turn();
        assertEquals(1, memory.known(indexer).size() + memory.known(second).size() >> 1);
        memory.turn();
        assertEquals(memory.known(indexer), memory.known(second));
        box(at(2, 1, 0));
        memory.turn();
        assertEquals(2, memory.known(indexer).size());
        millis += 5_000;
        memory.turn();                                  // de los dos, uno
        assertEquals(5, memory.known(indexer).size() + memory.known(second).size());
        memory.left(indexer);
        memory.left(second);
        memory.turn();
        assertEquals(5, memory.known(indexer).size() + memory.known(second).size());
    }

    private Session session(UUID who) {
        org.bukkit.entity.Player p = org.mockito.Mockito.mock(org.bukkit.entity.Player.class);
        org.mockito.Mockito.when(p.getUniqueId()).thenReturn(who);
        return new Session(p, indexer, new Stock(STACKS, STACKS::kind, STACKS::kind), nets, chests, (x, at) -> true, STACKS, () -> 0, memory);
    }

    private void read(Session s) {
        assertTrue(s.step(1_000_000));
        db.submit(c -> null).join();
        main.drain();
    }

    private static List<String> lines(Session s) {
        return s.stock().lines("", Stock.Order.AMOUNT).stream().map(l -> l.total() + " " + STACKS.kind(l.item()) + " " + l.far()).toList();
    }

    /** Al dueño se le suman los lejanos; al cargarse uno, cuenta lo que tiene de verdad. */
    @Test void theOwnerSeesTheFarOnesToo() {
        look(indexer);
        unload(far);
        nets.forget();
        Session s = session(OWNER);
        read(s);
        assertTrue(s.arrived());
        assertFalse(s.arrived());
        assertEquals(List.of("70 IRON_INGOT 70", "5 STONE 0", "1 DIRT 1"), lines(s));
        assertEquals(List.of(near, far), s.chests());
        assertEquals(1, s.farChests());
        assertEquals(1_005_000, s.seenAt(far));
        assertEquals(1_005_000, s.seenAt(of(DIRT, 1)));
        read(s);
        assertFalse(s.arrived(), "sin cambios no se vuelve a pedir");
        boxes.get(far)[0] = null;
        load(far);
        read(s);
        assertEquals(List.of("6 IRON_INGOT 0", "5 STONE 0", "1 DIRT 0"), lines(s));
        assertEquals(0, s.farChests());
        Session guest = session(UUID.randomUUID());
        unload(far);
        nets.forget();
        read(guest);
        assertEquals(List.of("5 STONE 0"), lines(guest));
    }

    @Test void oneByOne() {
        look(indexer);
        unload(far);
        memory.forget(indexer, far);
        assertEquals(List.of(), remembered(indexer));
        assertEquals(Set.of(near), memory.known(indexer));
    }
}
