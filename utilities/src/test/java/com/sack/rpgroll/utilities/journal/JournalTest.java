package com.sack.rpgroll.utilities.journal;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.journal.JournalHandler.Outcome;
import com.sack.rpgroll.utilities.storage.CoreMigrations;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JournalTest {
    @TempDir Path dir;

    private Database open() throws Exception {
        return Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("j.db"), "", "",
                Logger.getAnonymousLogger(), List.of(new CoreMigrations()));
    }

    private static JournalHandler handler(String kind, Outcome o, AtomicInteger calls) {
        return new JournalHandler() {
            public String kind() { return kind; }
            public Outcome reconcile(JournalEntry e) { calls.incrementAndGet(); return o; }
        };
    }

    private static void begin(Database db, Journal j, String kind) {
        db.transaction(c -> j.begin(c, kind, "{}")).join();
    }

    @Test void beginInsideTransactionIsRolledBackWithIt() throws Exception {
        try (Database db = open()) {
            Journal j = new Journal(db);
            assertThrows(CompletionException.class, () -> db.transaction(c -> {
                j.begin(c, "break", "{}");
                throw new java.sql.SQLException("boom");
            }).join());
            assertTrue(j.pending().join().isEmpty());
        }
    }

    @Test void reconcileApplyMarksApplied() throws Exception {
        try (Database db = open()) {
            Journal j = new Journal(db);
            j.register(handler("break", Outcome.APPLY, new AtomicInteger()));
            begin(db, j, "break");
            assertEquals(1, j.reconcileAll(Runnable::run).join());
            assertTrue(j.pending().join().isEmpty());
        }
    }

    @Test void reconcileRevertMarksReverted() throws Exception {
        try (Database db = open()) {
            Journal j = new Journal(db);
            j.register(handler("break", Outcome.REVERT, new AtomicInteger()));
            begin(db, j, "break");
            assertEquals(1, j.reconcileAll(Runnable::run).join());
            assertTrue(j.pending().join().isEmpty());
        }
    }

    @Test void retryLaterStaysPending() throws Exception {
        try (Database db = open()) {
            Journal j = new Journal(db);
            j.register(handler("break", Outcome.RETRY_LATER, new AtomicInteger()));
            begin(db, j, "break");
            assertEquals(0, j.reconcileAll(Runnable::run).join());
            assertEquals(1, j.pending().join().size());
        }
    }

    @Test void unknownKindStaysPendingAndWarnsOnce() throws Exception {
        try (Database db = open()) {
            Logger log = Logger.getAnonymousLogger();
            log.setUseParentHandlers(false);
            List<LogRecord> seen = new ArrayList<>();
            log.addHandler(new Handler() {
                public void publish(LogRecord r) { seen.add(r); }
                public void flush() { }
                public void close() { }
            });
            Journal j = new Journal(db, log);
            for (int i = 0; i < 3; i++) begin(db, j, "ghost");
            assertEquals(0, j.reconcileAll(Runnable::run).join());
            assertEquals(3, j.pending().join().size());
            assertEquals(1, seen.stream().filter(r -> r.getLevel() == Level.WARNING).count());
        }
    }

    @Test void reconcileIsIdempotent() throws Exception {
        try (Database db = open()) {
            Journal j = new Journal(db);
            AtomicInteger calls = new AtomicInteger();
            j.register(handler("break", Outcome.APPLY, calls));
            begin(db, j, "break");
            begin(db, j, "break");
            j.reconcileAll(Runnable::run).join();
            assertEquals(0, j.reconcileAll(Runnable::run).join());
            assertEquals(2, calls.get());
        }
    }

    @Test void breakPayloadRoundTrips() {
        BreakPayload p = new BreakPayload(UUID.randomUUID(), new BlockPos("world", 1, -2, 3), "generator", UUID.randomUUID());
        assertEquals(p, BreakPayload.fromJson(p.toJson()));
    }

    @Test void reconcileAllRunsOnceAtATime() throws Exception {
        try (Database db = open()) {
            Journal j = new Journal(db);
            AtomicInteger calls = new AtomicInteger();
            j.register(handler("break", Outcome.RETRY_LATER, calls));
            begin(db, j, "break");
            List<Runnable> mainQueue = new ArrayList<>();
            var first = j.reconcileAll(mainQueue::add);
            assertEquals(0, j.reconcileAll(Runnable::run).join()); // la primera sigue en marcha: no hace nada
            while (!first.isDone()) {
                db.submit(c -> null).join();
                List<Runnable> now = new ArrayList<>(mainQueue);
                mainQueue.clear();
                now.forEach(Runnable::run);
            }
            assertEquals(1, calls.get());
            j.reconcileAll(Runnable::run).join(); // terminada la primera, se puede volver a llamar
            assertEquals(2, calls.get());
        }
    }

    @Test void throwingEntryDoesNotStopTheRest() throws Exception {
        try (Database db = open()) {
            Journal j = new Journal(db, quiet());
            j.register(new JournalHandler() {
                public String kind() { return "boom"; }
                public Outcome reconcile(JournalEntry e) { throw new AssertionError("boom"); }
            });
            j.register(handler("break", Outcome.APPLY, new AtomicInteger()));
            begin(db, j, "boom");
            begin(db, j, "break");
            assertEquals(1, j.reconcileAll(Runnable::run).join());
            List<JournalEntry> left = j.pending().join();
            assertEquals(1, left.size());
            assertEquals("boom", left.get(0).kind());
        }
    }

    private static Logger quiet() {
        Logger log = Logger.getAnonymousLogger();
        log.setUseParentHandlers(false);
        return log;
    }
}
