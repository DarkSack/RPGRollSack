package com.sack.rpgroll.common.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLNonTransientConnectionException;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Logger;
import java.util.stream.Stream;

class DatabaseTest {

    private static final Logger LOG = Logger.getAnonymousLogger();
    private static final Schema.Step FIRST = d -> List.of("CREATE TABLE IF NOT EXISTS a(id " + d.shortText() + " PRIMARY KEY)");
    private static final Schema.Step SECOND = d -> List.of("ALTER TABLE a ADD COLUMN n INTEGER NOT NULL DEFAULT 7");

    @TempDir Path dir;

    private Database open(Schema.Step... steps) throws SQLException {
        return Database.open("Prueba", dir, null, getClass().getClassLoader(), List.of(steps), LOG);
    }

    private static int number(Database db, String sql) {
        return db.submit(c -> {
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
                rs.next();
                return rs.getInt(1);
            }
        }).join();
    }

    private static void run(Database db, String sql) {
        db.submit(c -> {
            try (Statement s = c.createStatement()) {
                return s.executeUpdate(sql);
            }
        }).join();
    }

    private List<Path> copies() throws Exception {
        Path backups = dir.resolve("backups");
        if (!Files.isDirectory(backups)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(backups)) {
            return files.toList();
        }
    }

    @Test
    void createsItsTablesOnce() throws Exception {
        try (Database db = open(FIRST)) {
            run(db, "INSERT INTO a VALUES ('x')");
        }
        try (Database db = open(FIRST)) {
            assertEquals(1, number(db, "SELECT COUNT(*) FROM a"));
            assertEquals(1, number(db, "SELECT version FROM schema_version"));
        }
        assertEquals(List.of(), copies());
    }

    @Test
    void addsOnlyTheMissingStepsAndCopiesTheFileFirst() throws Exception {
        try (Database db = open(FIRST)) {
            run(db, "INSERT INTO a VALUES ('x')");
        }
        try (Database db = open(FIRST, SECOND)) {
            assertEquals(7, number(db, "SELECT n FROM a"));
        }
        assertEquals(1, copies().size());
        assertTrue(copies().getFirst().getFileName().toString().startsWith("data-1-"));
    }

    @Test
    void aNewerDatabaseIsNotTouched() throws Exception {
        open(FIRST, SECOND).close();
        assertThrows(SQLException.class, () -> open(FIRST));
        try (Database db = open(FIRST, SECOND)) {
            assertEquals(2, number(db, "SELECT version FROM schema_version"));
        }
    }

    @Test
    void aFailedStepLeavesTheVersionItHad() throws Exception {
        open(FIRST).close();
        assertThrows(SQLException.class, () -> open(FIRST, d -> List.of("CREATE TABLE b(id INTEGER)", "esto no es SQL")));
        try (Database db = open(FIRST)) {
            assertEquals(0, number(db, "SELECT COUNT(*) FROM sqlite_master WHERE name = 'b'"));
        }
    }

    @Test
    void readsTheFileNameFromTheConfiguration() throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.set("sqlite.file", "otra.db");
        Database.open("Prueba", dir, config, getClass().getClassLoader(), List.of(FIRST), LOG).close();
        assertTrue(Files.exists(dir.resolve("otra.db")));
    }

    @Test
    void withoutItsDriverItSaysSo() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("type", "mysql");
        assertEquals("Falta el driver de MariaDB", assertThrows(SQLException.class,
                () -> Database.open("Prueba", dir, config, getClass().getClassLoader(), List.of(FIRST), LOG)).getMessage());
    }

    @Test
    void aLostConnectionIsReopenedOnTheNextJob() throws Exception {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        Connection fresh = mock(Connection.class);
        Database db = new Database("Prueba", executor, mock(Connection.class), LOG, () -> fresh);
        CompletableFuture<Object> lost = db.submit(c -> {
            throw new SQLNonTransientConnectionException("se cayó", "08000");
        });
        assertThrows(CompletionException.class, lost::join);
        assertTrue(db.down());
        assertSame(fresh, db.submit(c -> c).join());
        assertFalse(db.down());
        db.close();
    }

    @Test
    void anIdleConnectionIsCheckedBeforeItsUse() {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        Connection fresh = mock(Connection.class);
        long[] now = {0};
        Database db = new Database("Prueba", executor, mock(Connection.class), LOG, () -> fresh);
        db.clock = () -> now[0];
        now[0] = System.nanoTime() + Database.IDLE_CHECK_NANOS + 1;
        assertSame(fresh, db.submit(c -> c).join());
        assertSame(fresh, db.submit(c -> c).join());
        try {
            verify(fresh, never()).isValid(anyInt());
        } catch (SQLException e) {
            throw new AssertionError(e);
        }
        db.close();
    }

    @Test
    void closingWaitsForWhatIsPendingAndThenRefuses() throws Exception {
        Database db = open(FIRST);
        CountDownLatch go = new CountDownLatch(1);
        CompletableFuture<Integer> slow = db.submit(c -> {
            try {
                go.await();
            } catch (InterruptedException e) {
                throw new SQLException(e);
            }
            return 5;
        });
        go.countDown();
        db.close();
        assertEquals(5, slow.join());
        CompletionException late = assertThrows(CompletionException.class, () -> db.submit(c -> 1).join());
        assertInstanceOf(SQLException.class, late.getCause());
    }
}
