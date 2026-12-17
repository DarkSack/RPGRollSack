package com.sack.rpgroll.traders.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLNonTransientConnectionException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Logger;

/** La base MySQL se cae con el servidor en marcha (la de verdad es un SQLite al que se vuelve al «levantarla»). */
class DatabaseOutageTest {

    static final Logger LOG = Logger.getAnonymousLogger();

    @TempDir Path dir;
    final ExecutorService executor = Executors.newSingleThreadExecutor();
    final UUID player = UUID.randomUUID();
    Connection real;
    volatile boolean up;
    Database db;
    SqlTradeStore store;

    @BeforeEach
    void setUp() throws Exception {
        String url = "jdbc:sqlite:" + dir.resolve("data.db");
        Database.open(Dialect.SQLITE, url, "", "", LOG).close();
        real = DriverManager.getConnection(url);
        Connection dead = mock(Connection.class);
        when(dead.prepareStatement(org.mockito.ArgumentMatchers.anyString()))
                .thenThrow(new SQLNonTransientConnectionException("Socket error", "08000"));
        db = new Database(executor, dead, LOG, () -> {
            if (!up) {
                throw new SQLNonTransientConnectionException("Connection refused", "08000");
            }
            return real;
        });
        store = new SqlTradeStore(db, LOG);
    }

    @AfterEach
    void tearDown() throws Exception {
        executor.shutdownNow();
        real.close();
    }

    JournalRow row(JournalState state) {
        return new JournalRow(new UUID(0, 7), player, "goblin", "iron", state, new byte[0], new byte[0], null, 0, 1, 2);
    }

    /** Espera a que el hilo de la base acabe lo que tiene. */
    void settle() throws Exception {
        executor.submit(() -> { }).get();
    }

    @Test
    void writesWaitForTheDatabaseAndAreSavedInOrder() throws Exception {
        assertTrue(store.available());
        store.saveJournal(row(JournalState.PENDING));
        store.saveJournal(row(JournalState.COMMITTED));
        store.addMail(new MailRow(0, player, new byte[]{1}, null, 0, "entrega", 5));
        settle();
        assertFalse(store.available());
        settle();
        assertThrows(CompletionException.class, store.mail(player)::join);

        up = true;
        assertFalse(store.available()); // este intento es el que reconecta
        settle();
        assertTrue(store.available());
        assertEquals(JournalState.COMMITTED, store.journal(new UUID(0, 7)).join().orElseThrow().state());
        assertEquals(1, store.mail(player).join().size());
    }

    @Test
    void aMailSavedJustBeforeTheCutIsNotSavedTwice() throws Exception {
        up = true;
        MailRow mail = new MailRow(0, player, new byte[]{1}, "gold", 2, "entrega de 7", 5);
        store.addMail(mail);
        store.addMail(mail); // el mismo envío repetido porque la primera respuesta no llegó
        store.addMail(new MailRow(0, player, new byte[]{1}, "gold", 2, "entrega de 8", 5));
        assertEquals(List.of("entrega de 7", "entrega de 8"),
                store.mail(player).join().stream().map(MailRow::reason).toList());
    }

    @Test
    void aBadWriteDoesNotBlockTheOnesBehind() throws Exception {
        up = true;
        store.saveJournal(new JournalRow(new UUID(0, 9), player, null, null, JournalState.PENDING, null, null, null, 0,
                1, 2)); // trader y trade no admiten null
        store.saveJournal(new JournalRow(null, player, "x", "y", JournalState.PENDING, null, null, null, 0, 1, 2));
        store.saveJournal(row(JournalState.COMMITTED));
        assertTrue(store.journal(new UUID(0, 7)).join().isPresent());
        assertTrue(store.available());
    }

    @Test
    void anIdleConnectionIsCheckedAndReopened() throws Exception {
        Connection idle = mock(Connection.class);
        Connection fresh = mock(Connection.class);
        long[] now = {0};
        Database d = new Database(executor, idle, LOG, () -> fresh);
        d.clock = () -> now[0];
        now[0] = System.nanoTime() + Database.IDLE_CHECK_NANOS + 1;
        assertSame(fresh, d.submit(c -> c).join());
        assertSame(fresh, d.submit(c -> c).join());
        verify(fresh, never()).isValid(anyInt());
    }
}
