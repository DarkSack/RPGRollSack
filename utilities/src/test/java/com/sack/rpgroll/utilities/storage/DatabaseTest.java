package com.sack.rpgroll.utilities.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseTest {
    @TempDir Path dir;

    Database open() throws SQLException {
        return Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "", Logger.getAnonymousLogger(),
                List.of(new CoreMigrations()));
    }

    @Test void submitAfterCloseIsAFailedFutureNotAThrow() throws Exception {
        Database db = open();
        db.close();
        CompletableFuture<Integer> f = assertDoesNotThrow(() -> db.submit(c -> 1));
        CompletionException e = assertThrows(CompletionException.class, f::join);
        assertInstanceOf(SQLException.class, e.getCause());
    }

    @Test void closeWaitsAtMostFiveSecondsPerPhase() throws Exception {
        Database db = open();
        try {
            assertEquals(5_000, db.closeTimeoutMillis);
        } finally {
            db.close();
        }
    }

    @Test void mysqlUrlCarriesASocketTimeout() {
        // Sin socketTimeout una consulta a un MySQL que dejó de responder cuelga el hilo de la base para siempre.
        assertEquals("jdbc:mariadb://db.local:3307/estructuras?socketTimeout=30000",
                Database.mysqlUrl("db.local", 3307, "estructuras"));
    }

    @Test void closeNeverClosesTheConnectionUnderARunningTask() throws Exception {
        Database db = open();
        db.closeTimeoutMillis = 50;
        Connection conn = db.submit(c -> c).join();
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicBoolean closedUnderTask = new AtomicBoolean(true);
        CompletableFuture<Void> task = db.submit(c -> {
            started.countDown();
            // No hace caso de la interrupción, como un driver colgado.
            while (release.getCount() > 0) {
                try {
                    release.await();
                } catch (InterruptedException ignored) {
                    // sigue esperando
                }
            }
            closedUnderTask.set(c.isClosed());
            return null;
        });
        assertTrue(started.await(5, TimeUnit.SECONDS));

        long t0 = System.nanoTime();
        db.close(); // dos plazos sin terminar: vuelve sin cerrar la conexión
        assertTrue(System.nanoTime() - t0 < TimeUnit.SECONDS.toNanos(3), "close() no debe esperar a la tarea");
        assertFalse(conn.isClosed(), "la conexión sigue abierta mientras la tarea corre");

        release.countDown();
        task.get(5, TimeUnit.SECONDS);
        assertFalse(closedUnderTask.get(), "la tarea terminó con la conexión abierta");
        long end = System.currentTimeMillis() + 5000;
        while (!conn.isClosed() && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        assertTrue(conn.isClosed(), "la conexión se cierra cuando la tarea termina");
        for (Thread t : Thread.getAllStackTraces().keySet()) { // isClosed() se adelanta a soltar el archivo, y @TempDir lo borra
            if (t.getName().equals("RPGRoll-Utilities-DB-close")) t.join(5000);
        }
    }

    @Test void closeInterruptsATaskThatSleepsPastTheTimeout() throws Exception {
        Database db = open();
        db.closeTimeoutMillis = 50;
        Connection conn = db.submit(c -> c).join();
        CountDownLatch started = new CountDownLatch(1);
        AtomicBoolean interrupted = new AtomicBoolean();
        db.submit(c -> {
            started.countDown();
            try {
                Thread.sleep(60_000);
            } catch (InterruptedException e) {
                interrupted.set(true);
            }
            return null;
        });
        assertTrue(started.await(5, TimeUnit.SECONDS));

        long t0 = System.nanoTime();
        db.close();
        long took = System.nanoTime() - t0;

        assertTrue(took < TimeUnit.MILLISECONDS.toNanos(2 * 50 + 2000), "tardó " + took / 1_000_000 + " ms");
        assertTrue(interrupted.get(), "la tarea se interrumpió");
        assertTrue(conn.isClosed(), "con la tarea ya fuera, la conexión se cierra en el momento");
    }

    @Test void mysqlReopensAnIdleConnectionThatIsNoLongerValid() throws Exception {
        Connection dead = org.mockito.Mockito.mock(Connection.class);
        Connection fresh = org.mockito.Mockito.mock(Connection.class);
        org.mockito.Mockito.when(dead.isValid(2)).thenReturn(false);
        long[] now = {0};
        var exec = java.util.concurrent.Executors.newSingleThreadExecutor();
        Database db = new Database(exec, dead, Logger.getAnonymousLogger(), Dialect.MYSQL, null, () -> fresh, null);
        db.clock = () -> now[0];
        try {
            now[0] = System.nanoTime() + Database.IDLE_CHECK_NANOS + 1; // más de 60 s sin usarla
            assertSame(fresh, db.submit(c -> c).join());
            org.mockito.Mockito.verify(dead).close();
            assertSame(fresh, db.submit(c -> c).join()); // recién usada: no se vuelve a comprobar
            org.mockito.Mockito.verify(fresh, org.mockito.Mockito.never()).isValid(org.mockito.ArgumentMatchers.anyInt());
        } finally {
            exec.shutdownNow();
        }
    }

    /** Banco con MariaDB (2026-12-08): con trabajo cada pocos segundos nunca pasaban 60 s, y la conexión cerrada seguía. */
    @Test void mysqlReopensAClosedConnectionEvenWhenBusy() throws Exception {
        Connection dead = org.mockito.Mockito.mock(Connection.class);
        Connection fresh = org.mockito.Mockito.mock(Connection.class);
        org.mockito.Mockito.when(dead.isClosed()).thenReturn(true);
        var exec = java.util.concurrent.Executors.newSingleThreadExecutor();
        Database db = new Database(exec, dead, Logger.getAnonymousLogger(), Dialect.MYSQL, null, () -> fresh, null);
        db.clock = () -> 0; // siempre recién usada
        try {
            assertSame(fresh, db.submit(c -> c).join());
        } finally {
            exec.shutdownNow();
        }
    }

    /** Un error de conexión deja la conexión en duda: el trabajo siguiente la comprueba aunque se acabe de usar. */
    @Test void mysqlChecksTheConnectionAfterAConnectionError() throws Exception {
        Connection dead = org.mockito.Mockito.mock(Connection.class);
        Connection fresh = org.mockito.Mockito.mock(Connection.class);
        org.mockito.Mockito.when(dead.isValid(2)).thenReturn(false);
        var exec = java.util.concurrent.Executors.newSingleThreadExecutor();
        Database db = new Database(exec, dead, Logger.getAnonymousLogger(), Dialect.MYSQL, null, () -> fresh, null);
        db.clock = () -> 0;
        try {
            var failed = db.submit(c -> {
                throw new java.sql.SQLNonTransientConnectionException("Socket error", "08000");
            });
            assertThrows(java.util.concurrent.CompletionException.class, failed::join);
            assertSame(fresh, db.submit(c -> c).join());
            assertSame(fresh, db.submit(c -> c).join()); // ya sana: no se vuelve a comprobar
            org.mockito.Mockito.verify(fresh, org.mockito.Mockito.never()).isValid(org.mockito.ArgumentMatchers.anyInt());
        } finally {
            exec.shutdownNow();
        }
    }

    /** Con el servidor caído cada trabajo falla, y en cuanto vuelve el siguiente reabre. */
    @Test void mysqlKeepsTryingWhileTheServerIsDown() throws Exception {
        Connection dead = org.mockito.Mockito.mock(Connection.class);
        Connection fresh = org.mockito.Mockito.mock(Connection.class);
        org.mockito.Mockito.when(dead.isClosed()).thenReturn(true);
        int[] tries = {0};
        var exec = java.util.concurrent.Executors.newSingleThreadExecutor();
        Database db = new Database(exec, dead, Logger.getAnonymousLogger(), Dialect.MYSQL, null, () -> {
            if (++tries[0] < 3) throw new java.sql.SQLNonTransientConnectionException("Connection refused", "08000");
            return fresh;
        }, null);
        db.clock = () -> 0;
        try {
            assertThrows(java.util.concurrent.CompletionException.class, () -> db.submit(c -> c).join());
            assertThrows(java.util.concurrent.CompletionException.class, () -> db.submit(c -> c).join());
            assertSame(fresh, db.submit(c -> c).join());
        } finally {
            exec.shutdownNow();
        }
    }

    @Test void sqliteNeverChecksTheConnection() throws Exception {
        Connection c = org.mockito.Mockito.mock(Connection.class);
        var exec = java.util.concurrent.Executors.newSingleThreadExecutor();
        Database db = new Database(exec, c, Logger.getAnonymousLogger(), Dialect.SQLITE, null, null, null);
        db.clock = () -> Long.MAX_VALUE;
        try {
            assertSame(c, db.submit(x -> x).join());
            org.mockito.Mockito.verify(c, org.mockito.Mockito.never()).isValid(org.mockito.ArgumentMatchers.anyInt());
        } finally {
            exec.shutdownNow();
        }
    }
}
