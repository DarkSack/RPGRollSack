package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.MainQueue;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.api.DeviceType;
import com.sack.rpgroll.utilities.api.UtilitiesStorage.Companion;
import com.sack.rpgroll.utilities.audit.AuditLog;
import com.sack.rpgroll.utilities.storage.CoreMigrations;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;
import com.sack.rpgroll.utilities.storage.SqlWork;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Lo que una expansión guarda junto con los dispositivos. */
class CompanionSaveTest {
    @TempDir Path dir;
    Database db;
    DeviceRepository repo;
    final ChunkIndex index = new ChunkIndex();
    final MainQueue main = new MainQueue(Logger.getAnonymousLogger());
    final DeviceType type = mock(DeviceType.class);
    DeviceService service;

    /** Guarda un número; con {@code broken}, escribe y luego falla. */
    final class Fake implements Companion {
        int value;
        boolean pending = true, broken;
        final List<Throwable> results = new ArrayList<>();

        @Override public boolean pending() { return pending; }

        @Override public SqlWork<Void> take() {
            pending = false;
            int v = value;
            boolean fail = broken;
            return c -> {
                try (var s = c.createStatement()) {
                    s.execute("INSERT INTO mine(v) VALUES (" + v + ")");
                }
                if (fail) throw new SQLException("roto");
                return null;
            };
        }

        @Override public void done(Throwable failure) {
            results.add(failure);
            if (failure != null) pending = true;
        }
    }

    @BeforeEach void setUp() throws Exception {
        db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "", Logger.getAnonymousLogger(),
                List.of(new CoreMigrations()));
        db.submit(c -> {
            try (var s = c.createStatement()) {
                return s.execute("CREATE TABLE mine(v INTEGER)");
            }
        }).join();
        repo = new DeviceRepository(db);
        when(type.id()).thenReturn("dock");
        service = new DeviceService(db, repo, null, new AuditLog(db), index, null, null, null, null, null, main, null,
                null, null, null);
    }

    @AfterEach void close() { db.close(); }

    private Device dock() {
        Device d = new Device(UUID.randomUUID(), type, new BlockPos("w", 1, 64, 0), UUID.randomUUID(), "PRIVATE",
                DeviceState.OFF, new HashMap<>(), new DeviceInventory(0, null));
        repo.insert(d.toRow()).join();
        index.put(d);
        return d;
    }

    private void settle() {
        for (int i = 0; i < 3; i++) {
            db.submit(c -> null).join();
            main.drain();
        }
    }

    private String saved(Device d) {
        return repo.loadById(d.id).join().orElseThrow().dataJson();
    }

    private int count() {
        return db.submit(c -> {
            try (var s = c.createStatement(); var r = s.executeQuery("SELECT COUNT(*) FROM mine")) {
                r.next();
                return r.getInt(1);
            }
        }).join();
    }

    @Test void theCompanionAloneIsSaved() {
        Fake f = new Fake();
        service.companion("x", f);
        service.flushMoves();
        settle();
        assertEquals(1, count());
        assertEquals(java.util.Collections.singletonList(null), f.results);
        service.flushMoves(); // sin nada pendiente no escribe otra vez
        settle();
        assertEquals(1, count());
    }

    @Test void whatMovedTogetherIsSavedTogether() {
        Device d = dock();
        Fake f = new Fake();
        service.companion("x", f);
        d.data("k", "v");
        service.moved(d);
        service.flushMoves();
        settle();
        assertEquals(1, count());
        assertTrue(saved(d).contains("\"k\""));
        assertFalse(d.unsaved());
    }

    @Test void aBrokenCompanionLeavesNothingHalfWrittenAndIsAskedAgain() {
        Device d = dock();
        Fake f = new Fake();
        f.broken = true;
        service.companion("x", f);
        d.data("k", "v");
        service.moved(d);
        service.flushMoves();
        settle();
        assertEquals(0, count());
        assertTrue(saved(d).contains("\"k\""), "la fila del dispositivo se guarda sola");
        assertEquals(1, f.results.size());
        assertNotNull(f.results.getFirst());
        f.broken = false;
        service.flushMoves();
        settle();
        assertEquals(1, count());
        assertNull(f.results.getLast());
    }

    @Test void onceRemovedItIsNotAsked() {
        Fake f = new Fake();
        service.companion("x", f);
        service.companion("x", null);
        service.flushMoves();
        settle();
        assertEquals(0, count());
    }
}
