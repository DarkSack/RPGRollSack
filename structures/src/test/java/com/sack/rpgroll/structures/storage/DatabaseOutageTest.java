package com.sack.rpgroll.structures.storage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.SQLNonTransientConnectionException;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** MySQL corta la conexión con el servidor en marcha (la de verdad es un SQLite al que se vuelve al «levantarla»). */
class DatabaseOutageTest {

    static final Logger LOG = Logger.getAnonymousLogger();

    @TempDir Path dir;
    final ExecutorService executor = Executors.newSingleThreadExecutor();
    Connection real;
    volatile boolean up = true;
    volatile int opened;

    @BeforeEach
    void setUp() throws Exception {
        String url = "jdbc:sqlite:" + dir.resolve("data.db");
        Database.open(Dialect.SQLITE, url, "", "", LOG).close();
        real = DriverManager.getConnection(url);
    }

    @AfterEach
    void tearDown() throws Exception {
        executor.shutdownNow();
        real.close();
    }

    static SQLException cut() {
        return new SQLNonTransientConnectionException("Socket error", "08000");
    }

    Database over(Connection first) {
        return new Database(executor, first, LOG, () -> {
            if (!up) {
                throw new SQLNonTransientConnectionException("Connection refused", "08000");
            }
            opened++;
            return real;
        });
    }

    @Test
    void afterACutTheDatabaseComesBackWithoutARestart() throws Exception {
        Connection dead = mock(Connection.class);
        when(dead.prepareStatement(anyString())).thenThrow(cut());
        WorkbenchRepository repo = new WorkbenchRepository(over(dead), Dialect.SQLITE);
        up = false;
        assertThrows(CompletionException.class, repo.nextSerial()::join);
        assertThrows(CompletionException.class, repo.nextSerial()::join); // sigue caída: falla y no se queda colgada
        up = true;
        long first = repo.nextSerial().join();
        assertEquals(first + 1, repo.nextSerial().join());
        assertEquals(1, opened);
    }

    /** El corte llega al confirmar: esa conexión se queda sin autocommit y lo que se escriba en ella no se guarda. */
    @Test
    void aConnectionCutInsideATransactionIsNeverUsedAgain() throws Exception {
        Connection half = mock(Connection.class);
        doThrow(cut()).when(half).commit();
        when(half.isValid(anyInt())).thenReturn(true);
        Database db = over(half);
        assertThrows(CompletionException.class, db.submit(c -> {
            c.setAutoCommit(false);
            c.commit();
            return null;
        })::join);
        assertSame(real, db.submit(c -> c).join());
        verify(half).close();
    }

    @Test
    void anIdleConnectionIsCheckedAndReopened() throws Exception {
        Connection idle = mock(Connection.class); // isValid: false
        Database db = over(idle);
        long[] now = {System.nanoTime()};
        db.clock = () -> now[0];
        assertSame(idle, db.submit(c -> c).join());
        now[0] += Database.IDLE_CHECK_NANOS + 1;
        assertSame(real, db.submit(c -> c).join());
    }

    @Test
    void anOrdinaryErrorKeepsTheConnection() {
        Database db = over(real);
        assertThrows(CompletionException.class, db.submit(c -> {
            throw new SQLException("Duplicate entry", "23000");
        })::join);
        assertSame(real, db.submit(c -> c).join());
        assertEquals(0, opened);
    }
}
