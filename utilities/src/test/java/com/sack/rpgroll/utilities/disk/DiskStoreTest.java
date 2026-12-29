package com.sack.rpgroll.utilities.disk;

import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.disk.DiskStore.Entry;
import com.sack.rpgroll.utilities.disk.DiskStore.Ticket;
import com.sack.rpgroll.utilities.storage.CoreMigrations;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;
import com.sack.rpgroll.utilities.storage.SqlWork;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class DiskStoreTest {
    @TempDir Path dir;
    private final FakeStacks stacks = new FakeStacks();
    private final LinkedBlockingQueue<Runnable> main = new LinkedBlockingQueue<>();
    private final UUID drive = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final UUID who = UUID.randomUUID();
    private Database db;
    private DiskStore store;

    @BeforeEach void open() throws Exception {
        db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "", Logger.getAnonymousLogger(), List.of(new CoreMigrations()));
        store = fresh();
        on(store.load(drive));
    }

    @AfterEach void close() { db.close(); }

    private DiskStore fresh() { return new DiskStore(new DiskRepository(db), stacks, stacks::kind, t -> 1_024, main::add, () -> 5_000L); }

    /** Lo que haría el guardado de los dispositivos. */
    private void save() {
        if (!store.pending()) return;
        SqlWork<Void> work = store.take();
        db.transaction(work).join();
        store.done(null);
    }

    private <T> T on(CompletableFuture<T> f) {
        for (int i = 0; i < 500 && !f.isDone(); i++) {
            try {
                Runnable r = main.poll(10, TimeUnit.MILLISECONDS);
                if (r != null) r.run();
            } catch (InterruptedException e) { throw new IllegalStateException(e); }
        }
        assertTrue(f.isDone(), "no respondió");
        return f.join();
    }

    private Ticket filled(int stone) {
        Disk d = store.create("disk_1k", drive, who);
        d.add(stacks.of("STONE", 1), stone, false);
        return new Ticket(d.id(), d.key());
    }

    private long rows(String sql) {
        return db.submit(c -> {
            try (var s = c.createStatement(); var rs = s.executeQuery(sql)) {
                rs.next();
                return rs.getLong(1);
            }
        }).join();
    }

    @Test void onlyTheFirstOfTwoCopiesCounts() {
        Ticket inside = filled(5);
        assertEquals(Entry.INSIDE, on(store.check(inside)));
        Ticket out = store.leave(inside.id(), who).orElseThrow();
        assertNotEquals(inside.key(), out.key());
        assertEquals(Entry.COPY, on(store.check(inside)));
        assertEquals(Entry.OK, on(store.check(out)));
        store.enter(out, other, who);
        assertEquals(Entry.INSIDE, on(store.check(out)));
        assertEquals(other, store.get(out.id()).orElseThrow().drive());
        assertEquals(Entry.UNKNOWN, on(store.check(new Ticket(UUID.randomUUID(), "x"))));
    }

    @Test void noOldKeyEverWorksAgain() {
        Ticket t = filled(5);
        List<Ticket> old = new java.util.ArrayList<>(List.of(t));
        for (int i = 0; i < 3; i++) {
            t = store.leave(t.id(), who).orElseThrow();
            save();
            for (Ticket o : old) assertEquals(Entry.COPY, on(store.check(o)));
            store.enter(t, drive, who);
            save();
            old.add(t);
        }
    }

    /** Otro arranque: solo queda lo de la base. */
    @Test void itComesBackFromTheDatabase() {
        Ticket t = filled(5);
        Ticket out = store.leave(t.id(), who).orElseThrow();
        save();
        store = fresh();
        assertEquals(Entry.COPY, on(store.check(t)));
        assertEquals(Entry.OK, on(store.check(out)));
        store.enter(out, drive, who);
        assertEquals(5, store.get(out.id()).orElseThrow().amount(0));
        save();
        store = fresh();
        on(store.load(drive));
        assertEquals(5, store.get(out.id()).orElseThrow().amount(0));
    }

    @Test void anEmptyDiskLosesItsNumber() {
        Ticket t = filled(5);
        save();
        store.get(t.id()).orElseThrow().remove(0, 5);
        assertEquals(Optional.empty(), store.leave(t.id(), who));
        assertEquals(Entry.UNKNOWN, on(store.check(t)), "tampoco antes de guardarlo");
        save();
        assertEquals(0, rows("SELECT COUNT(*) FROM u_disk"));
        assertEquals(0, rows("SELECT COUNT(*) FROM u_disk_item"));
        assertEquals(Entry.UNKNOWN, on(store.check(t)));
    }

    @Test void onlyTheChangedLineIsWritten() {
        Ticket t = filled(1);
        Disk d = store.get(t.id()).orElseThrow();
        for (int i = 0; i < 62; i++) d.add(stacks.of("DIRT#" + i, 1), 1, false);
        save();
        db.submit(c -> {
            try (var s = c.createStatement()) { return s.executeUpdate("UPDATE u_disk_item SET amount = 777 WHERE line = 5"); }
        }).join();
        for (int i = 0; i < 100; i++) d.add(stacks.of("STONE", 1), 1, false);
        save();
        assertEquals(101, rows("SELECT amount FROM u_disk_item WHERE line = 0"));
        assertEquals(777, rows("SELECT amount FROM u_disk_item WHERE line = 5"), "las otras no se tocan");
        d.remove(5, 1);
        save();
        assertEquals(0, rows("SELECT COUNT(*) FROM u_disk_item WHERE line = 5"));
    }

    @Test void whatFailedIsWrittenWholeWithTheLatest() {
        Ticket t = filled(1);
        Disk d = store.get(t.id()).orElseThrow();
        store.take();
        d.add(stacks.of("STONE", 1), 1, false);
        store.done(new IllegalStateException("base caída"));
        assertTrue(store.pending());
        d.add(stacks.of("DIRT", 1), 3, false);
        save();
        assertFalse(store.pending());
        assertEquals(2, rows("SELECT amount FROM u_disk_item WHERE line = 0"));
        assertEquals(3, rows("SELECT amount FROM u_disk_item WHERE line = 1"));
    }

    @Test void aFailedDeleteIsTriedAgain() {
        Ticket t = filled(1);
        save();
        store.get(t.id()).orElseThrow().remove(0, 1);
        store.leave(t.id(), who);
        store.take();
        store.done(new IllegalStateException("base caída"));
        assertEquals(Entry.UNKNOWN, on(store.check(t)));
        save();
        assertEquals(0, rows("SELECT COUNT(*) FROM u_disk"));
    }

    @Test void unloadingWithUnsavedChangesKeepsThem() {
        Ticket t = filled(1);
        save();
        store.get(t.id()).orElseThrow().add(stacks.of("STONE", 1), 9, false);
        SqlWork<Void> work = store.take();
        store.unload(drive);
        CompletableFuture<Void> back = store.load(drive); // antes de que la base conteste
        on(back);
        assertEquals(10, store.get(t.id()).orElseThrow().amount(0));
        db.transaction(work).join();
        store.done(null);
        assertEquals(10, store.get(t.id()).orElseThrow().amount(0), "sigue cargada: no se suelta");
        store.unload(drive);
        assertTrue(store.get(t.id()).isEmpty());
        on(store.load(drive));
        assertEquals(10, store.get(t.id()).orElseThrow().amount(0));
    }

    @Test void seenDestroyedIsMarkedAndUsingItUnmarksIt() {
        Ticket t = filled(1);
        Ticket out = store.leave(t.id(), who).orElseThrow();
        save();
        on(store.lost(t));
        assertEquals(0, rows("SELECT COUNT(*) FROM u_disk WHERE lost_at IS NOT NULL"), "la copia muerta no cuenta");
        on(store.lost(out));
        assertEquals(5_000, rows("SELECT lost_at FROM u_disk"));
        assertEquals(Entry.OK, on(store.check(out)));
        store.enter(out, drive, who);
        save();
        assertEquals(0, rows("SELECT COUNT(*) FROM u_disk WHERE lost_at IS NOT NULL"));
    }

    @Test void aDestroyedDriveLeavesItsDisksOutAndLost() {
        Ticket t = filled(1);
        save();
        store.unload(drive);
        on(store.lostDrive(drive));
        assertEquals(1, rows("SELECT COUNT(*) FROM u_disk WHERE drive IS NULL AND lost_at = 5000"));
        assertEquals(Entry.OK, on(store.check(t)));
    }
}
