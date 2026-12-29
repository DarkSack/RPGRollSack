package com.sack.rpgroll.utilities.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.logging.Logger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class MigrationRunnerTest {
    @TempDir Path dir;

    static ModuleMigrations module(String name, List<List<String>> versions) {
        return new ModuleMigrations() {
            public String module() { return name; }
            public List<List<String>> versions(Dialect d) { return versions; }
        };
    }

    static final List<String> X1 = List.of("CREATE TABLE x_t(a INTEGER)", "INSERT INTO x_t(a) VALUES (1)");
    static final List<String> X2 = List.of("CREATE TABLE x_t2(a INTEGER)");

    Database open(ModuleMigrations... extra) throws SQLException {
        List<ModuleMigrations> all = new java.util.ArrayList<>(List.of(new CoreMigrations()));
        all.addAll(List.of(extra));
        return Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "",
                Logger.getAnonymousLogger(), all);
    }

    static int count(Database db, String sql) {
        return db.submit(c -> {
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
                rs.next();
                return rs.getInt(1);
            }
        }).join();
    }

    @Test void coreV1CreatesAllTables() throws Exception {
        try (Database db = open()) {
            for (String t : List.of("u_schema", "u_device", "u_device_inv", "u_trust", "u_journal", "u_audit", "u_absorbed")) {
                assertEquals(1, count(db, "SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name='" + t + "'"), t);
            }
        }
    }

    /** De la 5A-5C a la 5D: las tablas nuevas se añaden y las de antes no cambian. */
    @Test void v5ChangesNothingOfAV4() throws Exception {
        String url = "jdbc:sqlite:" + dir.resolve("v4.db");
        ModuleMigrations v4 = new ModuleMigrations() {
            @Override public String module() { return "core"; }
            @Override public List<List<String>> versions(Dialect d) { return new CoreMigrations().versions(d).subList(0, 4); }
        };
        List<String> tables = List.of("u_device", "u_device_inv", "u_device_fluid", "u_chest", "u_chest_move", "u_trust");
        List<String> before = new java.util.ArrayList<>();
        try (Database db = Database.open(Dialect.SQLITE, url, "", "", java.util.logging.Logger.getAnonymousLogger(), List.of(v4))) {
            db.submit(c -> {
                try (Statement s = c.createStatement()) {
                    s.executeUpdate("INSERT INTO u_device(id, type, world, x, y, z, owner, created_at, updated_at) VALUES('d','extractor','w',1,2,3,'o',1,1)");
                    s.executeUpdate("INSERT INTO u_device_inv VALUES('d',0,x'01')");
                    s.executeUpdate("INSERT INTO u_chest(id, world, x, y, z) VALUES('c','w',1,2,4)");
                    s.executeUpdate("INSERT INTO u_chest_move VALUES('c',1,'h',x'02',-16,5)");
                }
                return null;
            }).join();
            for (String t : tables) before.add(dump(db, t));
        }
        try (Database db = Database.open(Dialect.SQLITE, url, "", "", java.util.logging.Logger.getAnonymousLogger(), List.of(new CoreMigrations()))) {
            for (int i = 0; i < tables.size(); i++) assertEquals(before.get(i), dump(db, tables.get(i)));
            assertEquals(0, count(db, "SELECT COUNT(*) FROM u_index_chest") + count(db, "SELECT COUNT(*) FROM u_index_link"));
        }
    }

    /** De la 5D a la 6A: lo mismo con u_device_bin. */
    @Test void v6ChangesNothingOfAV5() throws Exception {
        String url = "jdbc:sqlite:" + dir.resolve("v5.db");
        ModuleMigrations v5 = new ModuleMigrations() {
            @Override public String module() { return "core"; }
            @Override public List<List<String>> versions(Dialect d) { return new CoreMigrations().versions(d).subList(0, 5); }
        };
        List<String> tables = List.of("u_device", "u_device_inv", "u_device_fluid", "u_chest", "u_chest_move", "u_trust", "u_index_chest", "u_index_link");
        List<String> before = new java.util.ArrayList<>();
        try (Database db = Database.open(Dialect.SQLITE, url, "", "", java.util.logging.Logger.getAnonymousLogger(), List.of(v5))) {
            db.submit(c -> {
                try (Statement s = c.createStatement()) {
                    s.executeUpdate("INSERT INTO u_device(id, type, world, x, y, z, owner, created_at, updated_at) VALUES('d','extractor','w',1,2,3,'o',1,1)");
                    s.executeUpdate("INSERT INTO u_device_inv VALUES('d',0,x'01')");
                    s.executeUpdate("INSERT INTO u_chest(id, world, x, y, z) VALUES('c','w',1,2,4)");
                    s.executeUpdate("INSERT INTO u_index_chest VALUES('w',1,2,4,x'03',7)");
                    s.executeUpdate("INSERT INTO u_index_link VALUES('w',1,2,4,'d','0,0')");
                    s.executeUpdate("INSERT INTO u_chest_move VALUES('c',1,'h',x'02',-16,5)");
                }
                return null;
            }).join();
            for (String t : tables) before.add(dump(db, t));
        }
        try (Database db = Database.open(Dialect.SQLITE, url, "", "", java.util.logging.Logger.getAnonymousLogger(), List.of(new CoreMigrations()))) {
            for (int i = 0; i < tables.size(); i++) assertEquals(before.get(i), dump(db, tables.get(i)));
            assertEquals(0, count(db, "SELECT COUNT(*) FROM u_device_bin"));
        }
    }

    @Test void v7ChangesNothingOfAV6() throws Exception {
        String url = "jdbc:sqlite:" + dir.resolve("v6.db");
        ModuleMigrations v6 = new ModuleMigrations() {
            @Override public String module() { return "core"; }
            @Override public List<List<String>> versions(Dialect d) { return new CoreMigrations().versions(d).subList(0, 6); }
        };
        List<String> tables = List.of("u_device", "u_device_inv", "u_device_fluid", "u_chest", "u_chest_move", "u_trust", "u_index_chest", "u_index_link", "u_device_bin");
        List<String> before = new java.util.ArrayList<>();
        try (Database db = Database.open(Dialect.SQLITE, url, "", "", java.util.logging.Logger.getAnonymousLogger(), List.of(v6))) {
            db.submit(c -> {
                try (Statement s = c.createStatement()) {
                    s.executeUpdate("INSERT INTO u_device(id, type, world, x, y, z, owner, created_at, updated_at) VALUES('d','extractor','w',1,2,3,'o',1,1)");
                    s.executeUpdate("INSERT INTO u_device_inv VALUES('d',0,x'01')");
                    s.executeUpdate("INSERT INTO u_device_bin VALUES('d',0,x'05',65536)");
                    s.executeUpdate("INSERT INTO u_chest(id, world, x, y, z) VALUES('c','w',1,2,4)");
                    s.executeUpdate("INSERT INTO u_index_chest VALUES('w',1,2,4,x'03',7)");
                    s.executeUpdate("INSERT INTO u_index_link VALUES('w',1,2,4,'d','0,0')");
                    s.executeUpdate("INSERT INTO u_chest_move VALUES('c',1,'h',x'02',-16,5)");
                }
                return null;
            }).join();
            for (String t : tables) before.add(dump(db, t));
        }
        try (Database db = Database.open(Dialect.SQLITE, url, "", "", java.util.logging.Logger.getAnonymousLogger(), List.of(new CoreMigrations()))) {
            for (int i = 0; i < tables.size(); i++) assertEquals(before.get(i), dump(db, tables.get(i)));
            assertEquals(0, count(db, "SELECT COUNT(*) FROM u_disk"));
        }
    }

    private static String dump(Database db, String table) {
        return db.submit(c -> {
            StringBuilder out = new StringBuilder();
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM " + table)) {
                while (rs.next()) for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) out.append(rs.getString(i)).append('|');
            }
            return out.toString();
        }).join();
    }

    @Test void secondModuleMigratesIndependently() throws Exception {
        try (Database db = open(module("x", List.of(X1)))) {
            assertEquals(7, count(db, "SELECT version FROM u_schema WHERE module='core'")); // v7: u_disk
            assertEquals(1, count(db, "SELECT version FROM u_schema WHERE module='x'"));
        }
    }

    @Test void addingAVersionOnlyRunsTheNewOne() throws Exception {
        open(module("x", List.of(X1))).close();
        try (Database db = open(module("x", List.of(X1, X2)))) {
            assertEquals(1, count(db, "SELECT COUNT(*) FROM x_t")); // v1 no se repitió
            assertEquals(2, count(db, "SELECT version FROM u_schema WHERE module='x'"));
            assertEquals(0, count(db, "SELECT COUNT(*) FROM x_t2"));
        }
    }

    @Test void newerDatabaseThanCodeRefusesToOpen() throws Exception {
        open().close();
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + dir.resolve("data.db"));
             Statement s = c.createStatement()) {
            s.execute("UPDATE u_schema SET version = 99 WHERE module = 'core'");
        }
        SQLException e = assertThrows(SQLException.class, this::open);
        assertTrue(e.getMessage().contains("más nueva"), e.getMessage());
    }

    @Test void backupIsTakenBeforeMigratingAnExistingDb() throws Exception {
        open(module("x", List.of(X1))).close();
        open(module("x", List.of(X1, X2))).close();
        try (Stream<Path> files = Files.list(dir.resolve("backups"))) {
            assertTrue(files.anyMatch(p -> p.getFileName().toString().startsWith("pre-migracion-x-v2-")
                    && p.getFileName().toString().endsWith(".db")));
        }
    }

    @Test void transactionRollsBackOnFailure() throws Exception {
        try (Database db = open()) {
            CompletionException e = assertThrows(CompletionException.class, () -> db.transaction(c -> {
                try (Statement s = c.createStatement()) {
                    s.execute("INSERT INTO u_audit(actor, action, created_at) VALUES ('a', 'b', 1)");
                }
                throw new SQLException("boom");
            }).join());
            assertInstanceOf(SQLException.class, e.getCause());
            assertEquals(0, count(db, "SELECT COUNT(*) FROM u_audit"));
            // y la conexión vuelve a autocommit
            assertTrue(db.submit(Connection::getAutoCommit).join());
        }
    }

    private void assertRolledBack(Throwable boom) throws Exception {
        try (Database db = open()) {
            assertThrows(CompletionException.class, () -> db.transaction(c -> {
                try (Statement s = c.createStatement()) {
                    s.execute("INSERT INTO u_audit(actor, action, created_at) VALUES ('a', 'b', 1)");
                }
                sneak(boom);
                return null;
            }).join());
            assertEquals(0, count(db, "SELECT COUNT(*) FROM u_audit"));
            assertTrue(db.submit(Connection::getAutoCommit).join());
        }
    }

    @SuppressWarnings("unchecked")
    private static <E extends Throwable> void sneak(Throwable t) throws E {
        throw (E) t;
    }

    @Test void transactionRollsBackOnRuntimeException() throws Exception {
        assertRolledBack(new IllegalStateException("boom"));
    }

    @Test void transactionRollsBackOnError() throws Exception {
        assertRolledBack(new AssertionError("boom"));
    }

    @Test void failingRollbackKeepsTheOriginalThrowable() {
        SQLException rollbackFailure = new SQLException("rollback roto");
        Connection fake = (Connection) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {Connection.class}, (proxy, method, args) -> {
                    if (method.getName().equals("rollback")) {
                        throw rollbackFailure;
                    }
                    return null;
                });
        IllegalStateException original = new IllegalStateException("original");
        IllegalStateException thrown = assertThrows(IllegalStateException.class, () -> Database.runTransaction(fake, c -> {
            throw original;
        }));
        assertSame(original, thrown);
        assertArrayEquals(new Throwable[] {rollbackFailure}, thrown.getSuppressed());
    }

    @Test void openFailureLeavesNoThreadRunning() throws Exception {
        assertThrows(SQLException.class, () -> Database.open(Dialect.SQLITE, "jdbc:sqlite:/nonexistent/dir/a.db",
                "", "", Logger.getAnonymousLogger(), List.of(new CoreMigrations())));
        long end = System.currentTimeMillis() + 3000;
        while (alive() && System.currentTimeMillis() < end) {
            Thread.sleep(20);
        }
        assertFalse(alive());
    }

    static boolean alive() {
        return Thread.getAllStackTraces().keySet().stream()
                .anyMatch(t -> t.isAlive() && "RPGRoll-Utilities-DB".equals(t.getName()));
    }

    @Test void lateModuleRegistrationMigrates() throws Exception {
        try (Database db = open()) {
            db.migrate(module("x", List.of(X1))).join();
            assertEquals(1, count(db, "SELECT version FROM u_schema WHERE module='x'"));
            assertEquals(1, count(db, "SELECT COUNT(*) FROM x_t"));
        }
    }

    @Test void mysqlInventoryIsMediumBlob() {
        assertTrue(new CoreMigrations().versions(Dialect.MYSQL).get(0).stream()
                .anyMatch(q -> q.contains("item MEDIUMBLOB NOT NULL")));
        assertTrue(new CoreMigrations().versions(Dialect.SQLITE).get(0).stream()
                .anyMatch(q -> q.contains("item BLOB NOT NULL")));
    }
}
