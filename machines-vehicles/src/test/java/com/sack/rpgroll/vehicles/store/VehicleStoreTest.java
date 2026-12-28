package com.sack.rpgroll.vehicles.store;

import com.sack.rpgroll.utilities.api.DeviceView;
import com.sack.rpgroll.utilities.api.UtilitiesStorage;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;
import com.sack.rpgroll.utilities.storage.SqlWork;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/** Con SQLite de verdad y caídas de mentira: el mundo y la base se quedan cada uno donde estaban. */
class VehicleStoreTest {
    @TempDir Path dir;
    Database db;
    long clock = 1_000_000;

    /** Una partida: la base, un chunk en memoria y el último guardado de ese chunk. */
    final class Session {
        final VehicleStore store;
        final DugLog dug;
        final PutLog puts;
        final Map<UUID, VehicleRow> vehicles = new HashMap<>();

        Session() {
            VehicleStore.Loaded l = VehicleStore.load(storage(), () -> clock).join();
            l.vehicles().forEach(v -> vehicles.put(v.id(), v));
            dug = l.dug();
            puts = l.puts();
            store = new VehicleStore(storage(), dug, puts, vehicles::get);
        }

        /** Guarda lo pendiente. */
        void save() {
            SqlWork<Void> w = store.take();
            Throwable failure = null;
            try {
                db.transaction(w).join();
            } catch (CompletionException e) {
                failure = e.getCause();
            }
            store.done(failure);
        }

        int ores(UUID v) {
            return (int) Arrays.stream(vehicles.get(v).cargo()).filter(java.util.Objects::nonNull).count();
        }

        void add(UUID v, byte[] ore) {
            VehicleRow r = vehicles.get(v);
            byte[][] cargo = r.cargo().clone();
            for (int i = 0; i < cargo.length; i++) {
                if (cargo[i] == null) {
                    cargo[i] = ore;
                    break;
                }
            }
            put(new VehicleRow(r.id(), r.type(), r.owner(), r.world(), r.x(), r.y(), r.z(), r.yaw(), r.energy(), r.modules(), r.options(), cargo, r.fluid(), r.mB(), r.made(), r.madeMb(), r.chests(), r.mine(), r.lastUsed()));
        }

        void put(VehicleRow r) {
            vehicles.put(r.id(), r);
            store.changed(r.id());
        }
    }

    /** El chunk: qué bloques quedan y sus datos. */
    record World(List<Integer> blocks, byte[] data) {}

    static final ChunkKey CHUNK = new ChunkKey("w", 0, 0);

    /** Pica el bloque {@code x} del chunk. */
    World dig(Session s, World w, UUID v, int x) {
        clock++;
        List<Integer> left = new ArrayList<>(w.blocks());
        assertTrue(left.remove((Integer) x));
        byte[] ore = {(byte) x};
        s.add(v, ore);
        return new World(left, s.dug.dug(v, "w", x, 60, 0, "STONE", List.of(ore)).encode());
    }

    /** Carga el chunk y aplica lo que haya que corregir. */
    World open(Session s, World w) {
        DugLog.Fix fix = s.dug.load(CHUNK, ChunkDug.decode(w.data()));
        List<Integer> left = new ArrayList<>(w.blocks());
        fix.clear().forEach(r -> left.remove((Integer) r.x()));
        fix.credit().forEach(e -> e.items().forEach(i -> s.add(e.vehicle(), i)));
        return new World(left, s.dug.current(CHUNK).encode());
    }

    UtilitiesStorage storage() {
        return new UtilitiesStorage() {
            @Override public Dialect dialect() { return db.dialect(); }
            @Override public <T> CompletableFuture<T> transaction(SqlWork<T> work) { return db.transaction(work); }
            @Override public void companion(Plugin owner, Companion companion) { }
            @Override public void moved(DeviceView device) { }
            @Override public void flush() { }
        };
    }

    @BeforeEach void setUp() throws Exception {
        db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "", Logger.getAnonymousLogger(), List.of(new VehicleMigrations()));
    }

    @AfterEach void close() { db.close(); }

    private static VehicleRow row(UUID id) {
        return new VehicleRow(id, "light_drill", new UUID(1, 2), "w", 1.5, 60, -3.25, 90, 1234, "front=drill_light", 3, new byte[18][], "lava", 2500, "fuel", 1500, "-3,64,7|", "1.5,60.0,-3.5,90.0,16,3,2,1,true", 77);
    }

    private World fresh(int blocks) {
        List<Integer> all = new ArrayList<>();
        for (int i = 1; i <= blocks; i++) all.add(i);
        return new World(all, null);
    }

    @Test void aVehicleComesBackAsItWas() {
        Session a = new Session();
        UUID id = UUID.randomUUID();
        a.put(row(id));
        a.add(id, new byte[] {1, 2, 3});
        a.save();
        clock += 1000;
        VehicleRow r = new Session().vehicles.get(id);
        assertEquals("light_drill", r.type());
        assertEquals(-3.25, r.z());
        assertEquals(1234, r.energy());
        assertEquals(18, r.cargo().length);
        assertArrayEquals(new byte[] {1, 2, 3}, r.cargo()[0]);
        assertNull(r.cargo()[1]);
        assertEquals(3, r.options());
        assertEquals("lava", r.fluid());
        assertEquals(2500, r.mB());
        assertEquals("fuel", r.made());
        assertEquals(1500, r.madeMb());
    }

    /** Un cofre posado vuelve si el chunk no llegó a guardarse, y no vuelve si sí o si lo levantaron otra vez. */
    @Test void aBoxPutDownComesBackOnlyIfTheWorldForgotIt() {
        Session a = new Session();
        long[] marks = a.puts.put("w", 3, 60, 4, new byte[] {9}, new long[0]);
        a.save();
        clock += 1000;
        assertEquals(List.of(), new Session().puts.load(CHUNK, marks));
        clock += 1000;
        Session b = new Session();
        assertTrue(b.puts.waiting(CHUNK));
        List<PutLog.Put> back = b.puts.load(CHUNK, new long[0]);
        assertArrayEquals(new byte[] {9}, back.getFirst().item());
        assertArrayEquals(marks, b.puts.marks(CHUNK, new long[] {1}, back)); // la que ya no es de nadie se olvida
        b.puts.lifted("w", 3, 60, 4);
        b.save();
        clock += 1000;
        assertFalse(new Session().puts.waiting(CHUNK));
    }

    @Test void asAnItemItHasNoWorld() {
        Session a = new Session();
        UUID id = UUID.randomUUID();
        VehicleRow r = row(id);
        a.put(new VehicleRow(id, r.type(), r.owner(), null, 0, 0, 0, 0, 5, "", 0, new byte[0][], null, 0, null, 0, null, null, 0));
        a.save();
        assertNull(new Session().vehicles.get(id).world());
    }

    /** Se piden todas las combinaciones de hasta dónde llegó cada lado: siempre quedan ocho entre bloques y minerales. */
    @Test void nothingIsLostOrDoubledWhereverEachSideStopped() {
        for (int worldAt = 0; worldAt <= 5; worldAt++) {
            for (int baseAt = 0; baseAt <= 5; baseAt++) {
                clock += 10_000;
                Session s = new Session();
                UUID v = UUID.randomUUID();
                s.put(row(v));
                s.save();
                World w = open(s, fresh(8)), saved = w;
                // el chunk es otro en cada vuelta: los números de las anteriores no estorban
                for (int i = 1; i <= 5; i++) {
                    w = dig(s, w, v, i);
                    if (i == worldAt) saved = w;
                    if (i == baseAt) s.save();
                }
                clock += 10_000; // caída
                Session t = new Session();
                World after = open(t, saved);
                String when = "mundo en " + worldAt + ", base en " + baseAt;
                assertEquals(8, after.blocks().size() + t.ores(v), when);
                assertEquals(8 - Math.max(worldAt, baseAt), after.blocks().size(), when);
                // y otra caída justo después, con el chunk guardado o sin guardar y la base guardada
                t.save();
                clock += 10_000;
                Session u = new Session();
                assertEquals(8, open(u, after).blocks().size() + u.ores(v), when + ", segunda caída");
                clock += 10_000;
                Session x = new Session();
                assertEquals(8, open(x, saved).blocks().size() + x.ores(v), when + ", segunda caída sin guardar el chunk");
                db.transaction(c -> {
                    try (var st = c.createStatement()) {
                        return st.executeUpdate("DELETE FROM mv_dug");
                    }
                }).join();
            }
        }
    }

    @Test void unloadingAndLoadingWithoutACrashChangesNothing() {
        Session s = new Session();
        UUID v = UUID.randomUUID();
        s.put(row(v));
        World w = open(s, fresh(4));
        w = dig(s, w, v, 1);
        s.save();
        w = dig(s, w, v, 2);
        s.dug.unload(CHUNK);
        World again = open(s, w);
        assertEquals(w.blocks(), again.blocks());
        assertEquals(2, s.ores(v));
        assertEquals(1, ChunkDug.decode(again.data()).open().size(), "solo lo que la base no ha confirmado");
    }

    @Test void twoVehiclesInTheSameChunkGetTheirOwn() {
        Session s = new Session();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        s.put(row(a));
        s.put(row(b));
        s.save();
        World w = open(s, fresh(4));
        w = dig(s, w, a, 1);
        w = dig(s, w, b, 2);
        w = dig(s, w, b, 3);
        clock += 10_000;
        Session t = new Session();
        World after = open(t, w);
        assertEquals(1, t.ores(a));
        assertEquals(2, t.ores(b));
        assertEquals(1, after.blocks().size());
    }

    @Test void aFailedSaveIsRepeatedWhole() {
        Session s = new Session();
        UUID v = UUID.randomUUID();
        s.put(row(v));
        World w = open(s, fresh(4));
        dig(s, w, v, 1);
        s.store.take();
        s.store.done(new RuntimeException("base caída"));
        assertTrue(s.store.pending());
        s.save();
        assertFalse(s.store.pending());
        clock += 10_000;
        Session t = new Session();
        assertEquals(1, t.ores(v));
        assertEquals(3, open(t, fresh(4)).blocks().size());
    }

    @Test void purgeForgetsOnlyWhatTheWorldHasSaved() {
        Session s = new Session();
        UUID v = UUID.randomUUID();
        s.put(row(v));
        World w = open(s, fresh(4));
        dig(s, w, v, 1);
        s.save();
        s.store.purge(clock + 500, 1000, List.of("w")).join();
        assertEquals(1, rows());
        s.store.purge(clock + 5000, 1000, List.of()).join(); // ese mundo no se guarda solo
        assertEquals(1, rows());
        s.store.purge(clock + 5000, 1000, List.of("w")).join();
        assertEquals(0, rows());
    }

    @Test void whatIsLeftFromBeforeWaitsForItsChunk() {
        Session s = new Session();
        UUID v = UUID.randomUUID();
        s.put(row(v));
        dig(s, open(s, fresh(4)), v, 1);
        s.save();
        clock += 10_000;
        Session t = new Session();
        t.store.purge(clock + 50_000, 1000, List.of("w")).join();
        assertEquals(1, rows(), "su chunk no se ha cargado");
        open(t, fresh(4));
        t.store.settled(CHUNK, clock);
        t.store.purge(clock + 50_000, 1000, List.of("w")).join();
        assertEquals(0, rows());
    }

    private int rows() {
        return db.submit(c -> {
            try (var st = c.createStatement(); var r = st.executeQuery("SELECT COUNT(*) FROM mv_dug")) {
                r.next();
                return r.getInt(1);
            }
        }).join();
    }
}
