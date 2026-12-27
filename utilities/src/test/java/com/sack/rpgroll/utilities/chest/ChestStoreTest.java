package com.sack.rpgroll.utilities.chest;

import com.sack.rpgroll.utilities.MainQueue;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.chest.ChestStore.Ready;
import com.sack.rpgroll.utilities.chest.ChestWorld.Kind;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.DeviceRepository;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.storage.CoreMigrations;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class ChestStoreTest {
    @TempDir Path dir;
    Database db;
    ChestRepository repo;
    DeviceRepository devices;
    final FakeStacks stacks = new FakeStacks();
    final MainQueue main = new MainQueue(Logger.getAnonymousLogger());
    final World world = new World();
    final BlockPos at = new BlockPos("w", 5, 64, 3);
    final BlockPos right = new BlockPos("w", 6, 64, 3);
    final BlockPos over = new BlockPos("w", 16, 64, 3);   // en el chunk de al lado
    ChestStore store;
    long now = 1_000;
    boolean dbDown;
    /** Lo que la base sabe que entró: lo que tienen las máquinas, con el signo cambiado. */
    int sent;

    /** Un mundo de cofres que se puede guardar y devolver a lo guardado. */
    final class World implements ChestWorld {
        final Map<BlockPos, ItemStack[]> chests = new HashMap<>();
        final Map<BlockPos, String> marks = new HashMap<>();
        final Map<ChunkKey, Set<BlockPos>> marked = new HashMap<>();
        final Map<BlockPos, List<BlockPos>> pairs = new HashMap<>();
        final Map<BlockPos, Kind> kinds = new HashMap<>();
        final List<String> dropped = new ArrayList<>();
        boolean autosaves = true;
        /** Los de otro plugin: su bloque principal según cada uno de los que ocupan. */
        final Map<BlockPos, BlockPos> customs = new HashMap<>();
        boolean accounts = true;
        boolean refusesStone;

        record Disk(Map<BlockPos, ItemStack[]> chests, Map<BlockPos, String> marks, Map<ChunkKey, Set<BlockPos>> marked) { }

        Disk save() {
            Map<BlockPos, ItemStack[]> c = new HashMap<>();
            chests.forEach((p, t) -> c.put(p, t.clone()));
            return new Disk(c, new HashMap<>(marks), new HashMap<>(marked));
        }

        void restore(Disk d) {
            chests.clear();
            d.chests().forEach((p, t) -> chests.put(p, t.clone()));
            marks.clear();
            marks.putAll(d.marks());
            marked.clear();
            marked.putAll(d.marked());
        }

        void put(BlockPos p, ItemStack... has) {
            chests.put(p, java.util.Arrays.copyOf(has, 27));
        }

        void remove(BlockPos p) {
            chests.remove(p);
            marks.remove(p);
        }

        @Override public boolean loaded(ChunkKey k) { return true; }
        @Override public boolean autosaves(String w) { return autosaves; }
        @Override public Kind kind(BlockPos p) { return customs.containsKey(p) ? Kind.CHEST : kinds.getOrDefault(p, chests.containsKey(p) ? Kind.CHEST : Kind.NONE); }
        @Override public List<BlockPos> halves(BlockPos p) { return customs.containsKey(p) ? List.of(customs.get(p)) : pairs.getOrDefault(p, List.of(p)); }
        @Override public ItemStack[] read(BlockPos half) { return chests.get(half).clone(); }
        @Override public void write(BlockPos half, int slot, ItemStack s) { chests.get(half)[slot] = s; }
        @Override public String mark(BlockPos half) { return marks.get(half); }
        @Override public void mark(BlockPos half, String s) { marks.put(half, s); }
        @Override public Set<BlockPos> marked(ChunkKey k) { return marked.getOrDefault(k, Set.of()); }
        @Override public void marked(ChunkKey k, Set<BlockPos> all) { marked.put(k, Set.copyOf(all)); }
        @Override public boolean custom(BlockPos p) { return customs.containsKey(p); }
        @Override public boolean marks(BlockPos p) { return accounts; }
        @Override public boolean takes(BlockPos p, ItemStack s) { return !refusesStone || !stacks.kind(s).equals("STONE"); }
        @Override public int push(BlockPos p, ItemStack s, boolean simulate) {
            ItemStack[] t = chests.get(p);
            int has = stacks.empty(t[0]) ? 0 : t[0].getAmount();
            if (has > 0 && !stacks.similar(t[0], s)) return 0;
            int in = Math.min(s.getAmount(), 100_000 - has);
            if (!simulate && in > 0) t[0] = stacks.withAmount(s, has + in);
            return in;
        }
        @Override public int pull(BlockPos p, int slot, int n) {
            ItemStack[] t = chests.get(p);
            int out = Math.min(n, t[slot].getAmount());
            t[slot] = stacks.withAmount(t[slot], t[slot].getAmount() - out);
            return out;
        }
        @Override public void drop(BlockPos p, ItemStack s) { dropped.add(s.getAmount() + " " + stacks.kind(s)); }
    }

    @BeforeEach void open() throws Exception {
        db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "", Logger.getAnonymousLogger(), List.of(new CoreMigrations()));
        repo = new ChestRepository(db);
        devices = new DeviceRepository(db);
        start();
    }

    @AfterEach void close() { db.close(); }

    /** Un arranque: la memoria se pierde, el mundo y la base se quedan. */
    private void start() {
        store = new ChestStore(world, repo, stacks, main, () -> send(), new AuditLog(db), () -> now, repo.chunks().join());
        store.keep(1_000);
    }

    private void load(BlockPos... in) {
        for (BlockPos p : in) store.onChunk(p.chunk(), false);
        settle();
    }

    private void settle() {
        for (int i = 0; i < 4; i++) {
            db.submit(c -> null).join();
            main.drain();
        }
    }

    /** Lo que hace DeviceService: manda lo pendiente y avisa del resultado cuando toca. */
    private void send() {
        if (!store.pending()) return;
        List<ChestLedger.Row> rows = store.take();
        if (rows.isEmpty()) return;
        if (dbDown) {
            ChestStore asked = store;
            main.execute(() -> asked.failed(rows));
            return;
        }
        rows.forEach(x -> sent += x.net().values().stream().mapToInt(Integer::intValue).sum());
        ChestStore asked = store;
        devices.saveBatch(List.of(), rows).whenComplete((f, ex) -> main.execute(() -> asked.saved(rows)));
    }

    private int amount(BlockPos p, String kind) {
        return store.count(p, s -> stacks.kind(s).equals(kind));
    }

    private void take(int n) {
        assertEquals(n, store.take(at, 0, n));
        store.endTick();
    }

    /** El juego guarda en otro hilo: un chunk recién descargado puede volver de su memoria, y una caída dejar en el disco lo de antes. */
    @Test void aChunkThatComesStraightBackIsNotOnTheDiskYet() {
        world.put(at, stacks.of("STONE", 64));
        World.Disk disk = world.save();
        load(at);
        for (int i = 0; i < 3; i++) {
            take(3);
            send();
            settle();
        }
        store.onUnload(at.chunk());
        load(at);
        take(2);
        send();
        settle();
        world.restore(disk);
        start();
        load(at);
        assertEquals(64 - 11, amount(at, "STONE"));
    }

    private List<String> audited() {
        return db.submit(c -> {
            List<String> out = new ArrayList<>();
            try (var s = c.createStatement(); var rs = s.executeQuery("SELECT action FROM u_audit ORDER BY id")) {
                while (rs.next()) out.add(rs.getString(1));
            }
            return out;
        }).join();
    }

    @Test void itFillsWhatIsThereAndThenTheHoles() {
        world.put(at, stacks.of("iron", 60), null, stacks.of("gold", 1));
        load(at);
        assertEquals(10, store.insert(at, stacks.of("iron", 10), true));
        assertEquals(60, amount(at, "iron"));
        assertEquals(10, store.insert(at, stacks.of("iron", 10), false));
        assertEquals(64, store.contents(at).get(0).getAmount());
        assertEquals(6, store.contents(at).get(1).getAmount());
        assertEquals(6, store.take(at, 1, 20));
        assertTrue(stacks.empty(store.contents(at).get(1)));
        assertEquals(0, store.take(at, 1, 5));
        assertEquals(64, amount(at, "iron"));
    }

    @Test void theChestThatWentBackLosesAgainWhatWasTaken() {
        world.put(at, stacks.of("iron", 64));
        load(at);
        take(16);
        send();
        World.Disk disk = world.save();                 // guardado con la primera tanda dentro
        settle();
        take(16);
        send();
        settle();
        world.restore(disk);
        start();
        load(at);
        assertEquals(32, amount(at, "iron"));
        assertEquals(List.of("chest.fixed"), audited());
    }

    @Test void theChestThatIsAheadGetsBackWhatNobodyReceived() {
        world.put(at, stacks.of("iron", 64));
        load(at);
        take(16);                                       // la máquina que lo recibió no llegó a la base
        World.Disk disk = world.save();
        world.restore(disk);
        start();
        load(at);
        assertEquals(64, amount(at, "iron"));
    }

    @Test void theSameChestIsLeftAlone() {
        world.put(at, stacks.of("iron", 64));
        load(at);
        take(16);
        send();
        settle();
        start();
        load(at);
        assertEquals(48, amount(at, "iron"));
        assertEquals(List.of(), audited());
        take(8);
        send();
        settle();
        start();
        load(at);
        assertEquals(40, amount(at, "iron"));
    }

    @Test void aChestUsedForTheFirstTimeSinceItsLastSaveIsRecognised() {
        world.put(at, stacks.of("iron", 64));
        World.Disk disk = world.save();
        load(at);
        take(16);
        send();
        take(4);
        send();
        settle();
        world.restore(disk);
        start();
        load(at);
        assertEquals(44, amount(at, "iron"));
        world.restore(world.save());
        start();
        load(at);
        assertEquals(44, amount(at, "iron"));            // y ya no se repite
    }

    @Test void aNewChestInTheSamePlaceDoesNotInherit() {
        world.put(at, stacks.of("iron", 64));
        load(at);
        take(16);
        send();
        settle();
        store.onGone(at);
        world.remove(at);
        settle();
        world.put(at, stacks.of("iron", 10));
        start();
        load(at);
        assertEquals(10, amount(at, "iron"));
    }

    /** Puesto con un comando o con WorldEdit encima del viejo, sin que nadie lo rompiera. */
    @Test void oneThatReplacedAnotherWithoutBreakingItDoesNotInherit() {
        world.put(at, stacks.of("iron", 64));
        load(at);
        take(16);
        send();
        settle();
        world.remove(at);
        world.put(at, stacks.of("iron", 30));
        start();
        load(at);
        assertEquals(30, amount(at, "iron"));
    }

    /** Se rompió, y una caída devuelve el cofre: con su marca, su cuenta sigue. */
    @Test void aBrokenChestThatComesBackIsStillCorrected() {
        world.put(at, stacks.of("iron", 64));
        load(at);
        take(16);
        World.Disk disk = world.save();                 // guardado sin confirmar
        send();
        settle();
        store.onGone(at);
        world.remove(at);
        settle();
        world.restore(disk);
        start();
        load(at);
        assertEquals(48, amount(at, "iron"));
        store.take(at, 0, 8);
        store.endTick();
        send();
        settle();
        world.restore(disk);
        start();
        load(at);
        assertEquals(40, amount(at, "iron"));            // ha vuelto: cuenta como los demás
    }

    @Test void aCopyWithTheMarkOfAnotherIsNew() {
        world.put(at, stacks.of("iron", 64));
        load(at);
        take(16);
        World.Disk before = world.save();
        send();
        settle();
        BlockPos copy = new BlockPos("w", 9, 64, 9);
        world.chests.put(copy, before.chests().get(at).clone());
        world.marks.put(copy, before.marks().get(at));
        world.marked(at.chunk(), Set.of(at, copy));
        start();
        load(at);
        assertEquals(48, amount(copy, "iron"));
        assertEquals(48, amount(at, "iron"));
        store.take(copy, 0, 8);
        store.endTick();
        assertNotEquals(ChestMark.decode(world.mark(at)).id(), ChestMark.decode(world.mark(copy)).id());
    }

    @Test void whatDoesNotFitFallsNextToItAndWhatIsGoneIsNoted() {
        world.put(at, stacks.of("iron", 64));
        load(at);
        take(16);
        World.Disk ahead = world.save();
        ItemStack[] full = ahead.chests().get(at);
        for (int i = 0; i < 27; i++) full[i] = stacks.of("dirt", 64); // un jugador lo llenó en ese segundo
        full[3] = stacks.of("iron", 60);
        world.restore(ahead);
        start();
        load(at);
        assertEquals(64, amount(at, "iron"));
        assertEquals(List.of("12 iron"), world.dropped);
        take64(3);
        send();
        settle();
        ahead.chests().get(at)[3] = stacks.of("iron", 5);
        world.restore(ahead);
        start();
        load(at);
        assertEquals(0, amount(at, "iron"));
        assertTrue(audited().contains("chest.missing"));
    }

    private void take64(int slot) {
        assertEquals(64, store.take(at, slot, 64));
        store.endTick();
    }

    @Test void eachHalfHasItsOwnAccount() {
        world.put(at, stacks.of("iron", 64));
        world.put(over, stacks.of("iron", 64));
        world.pairs.put(at, List.of(at, over));
        world.pairs.put(over, List.of(at, over));
        store.onChunk(at.chunk(), false);
        assertEquals(Ready.WAITING, store.ready(at));    // su otra mitad no está
        load(at, over);
        assertEquals(Ready.YES, store.ready(at));
        assertEquals(54, store.contents(at).size());
        store.take(at, 0, 10);
        store.take(over, 27, 20);
        store.endTick();
        World.Disk disk = world.save();
        send();
        settle();
        world.restore(disk);
        world.chests.get(over)[0] = stacks.of("iron", 64);  // solo su chunk se quedó atrás
        world.marks.remove(over);
        world.marked(over.chunk(), Set.of());
        start();
        load(at, over);
        assertEquals(98, amount(at, "iron"));
        store.onGone(over);
        world.remove(over);
        world.pairs.clear();
        store.take(at, 0, 4);
        store.endTick();
        assertEquals(50, amount(at, "iron"));
        assertEquals(27, store.contents(at).size());
    }

    @Test void readySaysWhy() {
        world.put(at);
        assertEquals(Ready.WAITING, store.ready(at));
        load(at);
        assertEquals(Ready.YES, store.ready(at));
        assertEquals(Ready.NO_CHEST, store.ready(right));
        world.kinds.put(at, Kind.LOCKED);
        assertEquals(Ready.LOCKED, store.ready(at));
        world.kinds.put(at, Kind.LOOT);
        assertEquals(Ready.LOCKED, store.ready(at));
        store.onUnload(at.chunk());
        assertEquals(Ready.WAITING, store.ready(at));
    }

    @Test void withTheBaseDownItStopsAndLosesNothing() {
        world.put(at, stacks.of("iron", 64), stacks.of("iron", 64), stacks.of("iron", 64), stacks.of("iron", 64));
        load(at);
        dbDown = true;
        for (int i = 0; i < 200; i++) {
            assertEquals(Ready.YES, store.ready(at));
            store.take(at, i / 64, 1);
            store.endTick();
            send();
            settle();
        }
        assertEquals(Ready.WAITING, store.ready(at));
        World.Disk disk = world.save();
        dbDown = false;
        assertTrue(store.pending());
        send();
        settle();
        assertEquals(Ready.YES, store.ready(at));
        world.restore(disk);
        start();
        load(at);
        assertEquals(56, amount(at, "iron"));
    }

    /** Volver a cargarlo antes de que la base conteste: ni se repite ni se deshace nada. */
    @Test void unloadingSendsWhatIsPendingFirst() {
        world.put(at, stacks.of("iron", 64));
        load(at);
        take(16);
        store.onUnload(at.chunk());
        assertFalse(store.pending());
        store.onChunk(at.chunk(), false);
        settle();
        assertEquals(48, amount(at, "iron"));
        assertEquals(Ready.YES, store.ready(at));
        dbDown = true;
        take(8);
        store.onUnload(at.chunk());
        load(at);
        assertEquals(40, amount(at, "iron"));
        dbDown = false;
        send();
        settle();
        start();
        load(at);
        assertEquals(40, amount(at, "iron"));
    }

    @Test void aChunkWithoutHistoryAsksNothing() {
        world.put(at);
        db.close();                                      // si preguntara, no contestaría nunca
        store.onChunk(at.chunk(), false);
        assertEquals(Ready.YES, store.ready(at));
        BlockPos far = new BlockPos("w", 500, 64, 3);
        world.put(far);
        store.onChunk(far.chunk(), true);
        assertEquals(Ready.YES, store.ready(far));
    }

    @Test void onlyTheOneBeingComparedIsClosed() {
        world.put(at, stacks.of("iron", 64));
        world.put(right);
        load(at);
        take(16);
        send();
        settle();
        start();
        store.onChunk(at.chunk(), false);
        assertTrue(store.waiting(at));
        assertFalse(store.waiting(right));
        settle();
        assertFalse(store.waiting(at));
    }

    /** Lo que el cofre ya tenía apuntado y ha tenido tiempo de guardarse se olvida; lo demás, no. */
    @Test void cleaningNeverForgetsWhatTheChestMayStillNeed() {
        world.put(at, stacks.of("iron", 64));
        load(at);
        take(10);
        send();
        settle();
        World.Disk disk = world.save();                  // con la tanda 1 abierta en su marca
        store.clean();
        settle();
        now += 999;
        store.clean();
        settle();
        world.restore(disk);
        start();
        load(at);
        assertEquals(54, amount(at, "iron"));
        store.clean();
        take(4);
        send();
        settle();
        store.clean();
        now += 2_000;
        world.autosaves = false;
        store.clean();
        settle();
        assertEquals(2, rows());
        world.autosaves = true;
        store.clean();                              // olvida hasta la 1, que es lo que llevaba entonces
        settle();
        assertEquals(1, rows());
    }

    private int rows() {
        return db.submit(c -> {
            try (var s = c.createStatement(); var rs = s.executeQuery("SELECT COUNT(*) FROM u_chest_move")) {
                rs.next();
                return rs.getInt(1);
            }
        }).join();
    }

    /** Cortes en cualquier momento: el cofre dice siempre lo que dice la base. */
    @Test void anyCutEndsWhereTheBaseSays() {
        Random r = new Random(11);
        for (int run = 0; run < 150; run++) {
            BlockPos p = new BlockPos("w", run * 16, 64, 0);
            world.put(p, stacks.of("iron", 64), stacks.of("iron", 64));
            World.Disk disk = world.save();
            sent = 0;
            load(p);
            for (int cut = 0; cut < 3; cut++) {
                int steps = r.nextInt(14);
                for (int i = 0; i < steps; i++) {
                    switch (r.nextInt(8)) {
                        case 0, 1 -> { store.take(p, r.nextInt(2), 1 + r.nextInt(9)); store.endTick(); }
                        case 2, 3 -> { store.insert(p, stacks.of("iron", 1 + r.nextInt(9)), false); store.endTick(); }
                        case 4 -> { store.endTick(); send(); }
                        case 5 -> main.drain();
                        case 6 -> { store.onUnload(p.chunk()); disk = world.save(); load(p); }
                        default -> disk = world.save();
                    }
                }
                db.submit(c -> null).join();
                int said = 128 + sent;
                world.restore(disk);
                while (main.drain() > 0) { } // las respuestas de antes del corte ya no las oye nadie
                start();
                load(p);
                assertEquals(said, amount(p, "iron"), "historia " + run + ", corte " + cut);
                disk = world.save();
            }
        }
    }

    // --- Sacar por objeto ---

    @Test void removingByItemEmptiesTheSmallStacksFirstOnBothHalves() {
        world.pairs.put(at, List.of(at, right));
        world.pairs.put(right, List.of(at, right));
        world.put(at, stacks.of("STONE", 64), stacks.of("DIRT", 5), stacks.of("STONE", 10));
        world.put(right, stacks.of("STONE", 20));
        load(at);
        assertEquals(30, store.remove(right, stacks.of("STONE", 1), 30));
        assertEquals(64, world.chests.get(at)[0].getAmount(), "la pila grande, intacta");
        assertTrue(stacks.empty(world.chests.get(at)[2]));
        assertTrue(stacks.empty(world.chests.get(right)[0]));
        store.endTick();
        assertEquals(2, store.take().size(), "cada mitad apunta lo suyo");
        assertEquals(64, store.remove(at, stacks.of("STONE", 1), 500), "lo que hay, aunque pidan más");
        assertEquals(0, store.remove(at, stacks.of("STONE", 1), 1));
        assertEquals(5, amount(at, "DIRT"));
    }

    @Test void itIsSettledOnceTheBaseHasIt() {
        world.put(at, stacks.of("STONE", 64));
        load(at);
        assertTrue(store.settled(at));
        store.remove(at, stacks.of("STONE", 1), 1);
        assertFalse(store.settled(at));
        send();
        assertFalse(store.settled(at), "enviado, pero sin confirmar");
        settle();
        assertTrue(store.settled(at));
    }

    /** Una shulker no entra en otra; quién no admite qué lo dice el mundo. */
    @Test void whatItDoesNotTakeStaysOut() {
        world.put(at);
        world.refusesStone = true;
        load(at);
        assertEquals(0, store.insert(at, stacks.of("STONE", 5), true));
        assertEquals(0, store.insert(at, stacks.of("STONE", 5), false));
        assertEquals(5, store.insert(at, stacks.of("DIRT", 5), false));
    }

    /** Una caja que se recoge lleva su marca dentro del ítem: al volver a ponerla es otra. */
    @Test void aBoxPickedUpAndPlacedAgainStartsOver() {
        world.put(at, stacks.of("STONE", 64));
        load(at);
        take(10);
        send();
        settle();
        String mark = world.marks.get(at);
        store.onGone(at);
        world.remove(at);
        settle();
        world.put(at, stacks.of("STONE", 54));
        world.marks.put(at, mark);
        assertEquals(4, store.take(at, 0, 4));
        store.endTick();
        assertNotEquals(ChestMark.decode(mark).id(), ChestMark.decode(world.marks.get(at)).id());
        send();
        settle();
        start();
        load(at);
        assertEquals(50, amount(at, "STONE"));
    }

    // --- Contenedores de otros plugins ---

    private void custom(ItemStack... has) {
        world.put(at, has);
        world.customs.put(at, at);
        world.customs.put(right, at);
    }

    /** Donde nunca se movió nada no hay qué comparar, ni hace falta que avisara al aparecer. */
    @Test void aCustomOneInAChunkWithoutHistoryIsReadyAtOnce() {
        load(at);
        custom(stacks.of("STONE", 64));
        assertEquals(Ready.YES, store.ready(right));
        assertEquals(List.of(at), store.halves(right));
        world.customs.clear();
        world.remove(at);
        assertEquals(Ready.NO_CHEST, store.ready(at));
    }

    @Test void aCustomOneHoldsMoreThanAStack() {
        load(at);
        custom(stacks.of("STONE", 99_990));
        store.onBox(at);
        settle();
        assertEquals(99_990, amount(at, "STONE"));
        assertEquals(10, store.insert(at, stacks.of("STONE", 64), true));
        assertEquals(10, store.insert(at, stacks.of("STONE", 64), false));
        assertEquals(100_000, amount(at, "STONE"));
        assertEquals(0, store.insert(at, stacks.of("DIRT", 1), false));
        assertEquals(1_000, store.remove(right, stacks.of("STONE", 1), 1_000));
        assertEquals(99_000, amount(right, "STONE"));
    }

    /** El corte deja el contenedor como estaba y la base no: se corrige en los dos sentidos. */
    @Test void aCustomOneIsCorrectedAfterACut() {
        load(at);
        custom(stacks.of("STONE", 5_000));
        store.onBox(at);
        settle();
        take(100);
        World.Disk disk = world.save();
        send();
        settle();
        store.insert(at, stacks.of("STONE", 30), false);
        take(500);
        send();
        settle();
        world.restore(disk);
        start();
        load(at);
        assertEquals(Ready.WAITING, store.ready(at));
        settle();
        assertEquals(5_000 - 100 + 30 - 500, amount(at, "STONE"));
        assertEquals(-570, sent);
    }

    /** Se usó por primera vez después de su último guardado: vuelve sin marca, y se le reconoce por el sitio. */
    @Test void aCustomOneUsedForTheFirstTimeSinceItsLastSaveIsRecognised() {
        load(at);
        custom(stacks.of("STONE", 64));
        World.Disk disk = world.save();
        store.onBox(at);
        settle();
        take(20);
        send();
        settle();
        world.restore(disk);
        world.customs.clear();
        start();
        load(at);                    // el chunk, todavía sin él: no se da por perdido
        world.customs.put(at, at);
        store.onBox(at);
        settle();
        assertEquals(44, amount(at, "STONE"));
    }

    @Test void withTheBaseDownACustomOneAsksOnceASecond() {
        load(at);
        custom(stacks.of("STONE", 64));
        take(1);
        send();
        settle();
        store.onBoxUnload(at);
        ChestRepository down = org.mockito.Mockito.mock(ChestRepository.class);
        org.mockito.Mockito.when(down.load(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
                .thenAnswer(i -> java.util.concurrent.CompletableFuture.failedFuture(new java.sql.SQLException("caída")));
        store = new ChestStore(world, down, stacks, main, () -> { }, new AuditLog(db), () -> now, null);
        store.onChunk(at.chunk(), true);
        for (int i = 0; i < 5; i++) {
            assertEquals(Ready.WAITING, store.ready(at));
            main.drain();
        }
        org.mockito.Mockito.verify(down, org.mockito.Mockito.times(1)).load(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
        store.second();
        main.drain();
        org.mockito.Mockito.verify(down, org.mockito.Mockito.times(2)).load(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test void aCustomOneWithoutDataWorksAndNotesNothing() {
        world.accounts = false;
        load(at);
        custom(stacks.of("STONE", 64));
        assertEquals(Ready.YES, store.ready(at));
        take(20);
        assertFalse(store.pending());
        assertTrue(world.marks.isEmpty());
        assertTrue(store.settled(at));
    }

    @Test void unloadingACustomOneSendsFirstAndKeepsItsAccount() {
        load(at);
        custom(stacks.of("STONE", 64));
        store.onBox(at);
        settle();
        assertEquals(10, store.take(at, 0, 10));
        store.onBoxUnload(at);
        assertEquals(-10, sent);
        assertNotNull(world.marks.get(at), "con la marca puesta antes de guardarse");
        assertEquals(Ready.WAITING, store.ready(at));
        settle();
        assertEquals(Ready.YES, store.ready(at));
        assertEquals(54, amount(at, "STONE"));
    }

    @Test void theChunkOfACustomOneLeavesItAlone() {
        load(at);
        custom(stacks.of("STONE", 64));
        store.onBox(at);
        settle();
        take(10);
        store.onUnload(at.chunk());  // sus datos se guardan aparte: aún no se va
        store.onBoxUnload(at);
        settle();
        load(at);
        store.onBox(at);
        settle();
        assertEquals(54, amount(at, "STONE"));
        assertEquals(-10, sent);
    }

    @Test void aCustomOneThatIsRemovedDoesNotPassOnItsAccount() {
        load(at);
        custom(stacks.of("STONE", 64));
        store.onBox(at);
        settle();
        take(10);
        store.onGone(at);
        world.remove(at);
        settle();
        custom(stacks.of("DIRT", 7));
        start();
        load(at);
        store.onBox(at);
        settle();
        assertEquals(7, amount(at, "DIRT"));
        assertEquals(0, amount(at, "STONE"));
    }
}
