package com.sack.rpgroll.traders.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Stream;

class MigrationsTest {

    @TempDir Path dir;
    Path backups;

    @BeforeEach
    void setUp() {
        backups = dir.resolve("backups");
    }

    static Connection open(Path file) throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + file);
    }

    void run(Connection c) throws SQLException {
        Migrations.run(c, Dialect.SQLITE, backups, Logger.getAnonymousLogger());
    }

    static int count(Connection c, String table) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    List<Path> copies() throws Exception {
        if (!Files.isDirectory(backups)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(backups)) {
            return files.toList();
        }
    }

    @Test
    void v1DatabaseKeepsItsDataAndIsBackedUp() throws Exception {
        try (Connection c = open(dir.resolve("data.db"))) {
            try (Statement s = c.createStatement()) {
                for (String sql : Migrations.v1(Dialect.SQLITE)) {
                    s.execute(sql);
                }
                s.execute("CREATE TABLE schema_version(version INTEGER NOT NULL)");
                s.execute("INSERT INTO schema_version VALUES (1)");
                s.execute("INSERT INTO mailbox(player, money, reason, created_at) VALUES ('p', 0, 'r', 1)");
            }
            run(c);
            assertEquals(7, Migrations.currentVersion(c, Dialect.SQLITE));
            assertEquals(1, count(c, "mailbox"));
            assertEquals(0, count(c, "trader_instance"));
        }
        assertEquals(1, copies().size());
        assertEquals(true, copies().get(0).getFileName().toString().startsWith("data-1-"));
        try (Connection c = open(copies().get(0))) {
            assertEquals(1, count(c, "mailbox"));
        }
    }

    @Test
    void newDatabaseHasNoBackupAndRunTwiceDoesNothing() throws Exception {
        try (Connection c = open(dir.resolve("data.db"))) {
            run(c);
            run(c);
            assertEquals(7, Migrations.currentVersion(c, Dialect.SQLITE));
        }
        assertFalse(Files.exists(backups));
    }

    @Test
    void v2DatabaseKeepsItsDataAndIsBackedUp() throws Exception {
        try (Connection c = open(dir.resolve("data.db"))) {
            try (Statement s = c.createStatement()) {
                for (String sql : Stream.concat(Migrations.v1(Dialect.SQLITE).stream(),
                        Migrations.v2(Dialect.SQLITE).stream()).toList()) {
                    s.execute(sql);
                }
                s.execute("CREATE TABLE schema_version(version INTEGER NOT NULL)");
                s.execute("INSERT INTO schema_version VALUES (2)");
                s.execute("INSERT INTO tx_journal(tx, player, trader, trade, state, money, created_at, updated_at)"
                        + " VALUES ('a', 'p', 't', 't', 'COMMITTED', 0, 1, 1)");
                s.execute("INSERT INTO stock_usage(scope_key, trade, used, window_start) VALUES ('k', 't', 1, 1)");
                s.execute("INSERT INTO trader_instance VALUES ('a', 't', 'w', 0, 0, 0, 0, 1)");
            }
            run(c);
            assertEquals(7, Migrations.currentVersion(c, Dialect.SQLITE));
            for (String table : List.of("tx_journal", "stock_usage", "trader_instance")) {
                assertEquals(1, count(c, table), table);
            }
            assertEquals(0, count(c, "price_demand"));
        }
        assertEquals(1, copies().size());
        assertEquals(true, copies().get(0).getFileName().toString().startsWith("data-2-"));
    }

    /** La de un servidor con la 0.3.0. */
    @Test
    void v3DatabaseKeepsItsDataAndIsBackedUp() throws Exception {
        try (Connection c = open(dir.resolve("data.db"))) {
            try (Statement s = c.createStatement()) {
                for (String sql : Stream.of(Migrations.v1(Dialect.SQLITE), Migrations.v2(Dialect.SQLITE),
                        Migrations.v3(Dialect.SQLITE)).flatMap(List::stream).toList()) {
                    s.execute(sql);
                }
                s.execute("CREATE TABLE schema_version(version INTEGER NOT NULL)");
                s.execute("INSERT INTO schema_version VALUES (3)");
                s.execute("INSERT INTO tx_journal(tx, player, trader, trade, state, money, created_at, updated_at)"
                        + " VALUES ('a', 'p', 't', 't', 'COMMITTED', 0, 1, 1)");
                s.execute("INSERT INTO stock_usage(scope_key, trade, used, window_start) VALUES ('k', 't', 1, 1)");
                s.execute("INSERT INTO trader_instance VALUES ('a', 't', 'w', 0, 0, 0, 0, 1)");
                s.execute("INSERT INTO price_demand VALUES ('t', 't', 0.1, 1, 1, 0.1)");
            }
            run(c);
            run(c);
            assertEquals(7, Migrations.currentVersion(c, Dialect.SQLITE));
            for (String table : List.of("tx_journal", "stock_usage", "trader_instance", "price_demand")) {
                assertEquals(1, count(c, table), table);
            }
            assertEquals(0, count(c, "reputation"));
        }
        assertEquals(1, copies().size());
        assertEquals(true, copies().get(0).getFileName().toString().startsWith("data-3-"));
    }

    /** La de un servidor con la 0.4.0. */
    @Test
    void v4DatabaseKeepsItsDataAndIsBackedUp() throws Exception {
        try (Connection c = open(dir.resolve("data.db"))) {
            try (Statement s = c.createStatement()) {
                for (String sql : Stream.of(Migrations.v1(Dialect.SQLITE), Migrations.v2(Dialect.SQLITE),
                        Migrations.v3(Dialect.SQLITE), Migrations.v4(Dialect.SQLITE)).flatMap(List::stream).toList()) {
                    s.execute(sql);
                }
                s.execute("CREATE TABLE schema_version(version INTEGER NOT NULL)");
                s.execute("INSERT INTO schema_version VALUES (4)");
                s.execute("INSERT INTO tx_journal(tx, player, trader, trade, state, money, created_at, updated_at)"
                        + " VALUES ('a', 'p', 't', 't', 'COMMITTED', 0, 1, 1)");
                s.execute("INSERT INTO stock_usage(scope_key, trade, used, window_start) VALUES ('k', 't', 1, 1)");
                s.execute("INSERT INTO trader_instance VALUES ('a', 't', 'w', 0, 0, 0, 0, 1)");
                s.execute("INSERT INTO price_demand VALUES ('t', 't', 0.1, 1, 1, 0.1)");
                s.execute("INSERT INTO reputation VALUES ('p', 'trader:t', 5, 1, 1, 5, 1)");
            }
            run(c);
            run(c);
            assertEquals(7, Migrations.currentVersion(c, Dialect.SQLITE));
            for (String table : List.of("tx_journal", "stock_usage", "trader_instance", "price_demand", "reputation")) {
                assertEquals(1, count(c, table), table);
            }
            assertEquals(0, count(c, "player_contract"));
            assertEquals(0, count(c, "board_reroll"));
        }
        assertEquals(1, copies().size());
        assertEquals(true, copies().get(0).getFileName().toString().startsWith("data-4-"));
    }

    /** La de un servidor con la 0.7.1: cada fila del diario era una unidad. */
    @Test
    void v6JournalRowsCountOne() throws Exception {
        try (Connection c = open(dir.resolve("data.db"))) {
            try (Statement s = c.createStatement()) {
                for (String sql : Stream.of(Migrations.v1(Dialect.SQLITE), Migrations.v2(Dialect.SQLITE),
                        Migrations.v3(Dialect.SQLITE), Migrations.v4(Dialect.SQLITE), Migrations.v5(Dialect.SQLITE),
                        Migrations.v6(Dialect.SQLITE)).flatMap(List::stream).toList()) {
                    s.execute(sql);
                }
                s.execute("CREATE TABLE schema_version(version INTEGER NOT NULL)");
                s.execute("INSERT INTO schema_version VALUES (6)");
                s.execute("INSERT INTO tx_journal(tx, player, trader, trade, state, money, created_at, updated_at)"
                        + " VALUES ('a', 'p', 't', 't', 'COMMITTED', 3, 1, 1)");
            }
            run(c);
            run(c);
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT times, money FROM tx_journal")) {
                assertEquals(true, rs.next());
                assertEquals(1, rs.getInt(1));
                assertEquals(3, rs.getDouble(2));
            }
        }
        assertEquals(1, copies().size());
        assertEquals(true, copies().get(0).getFileName().toString().startsWith("data-6-"));
    }

    /** Con un millón de filas, el monitor pasaba de 4 s en MariaDB. */
    @Test
    void theMonitorReadsOnlyItsIndex() throws Exception {
        try (Connection c = open(dir.resolve("data.db"))) {
            run(c);
            StringBuilder plan = new StringBuilder();
            try (Statement s = c.createStatement();
                    ResultSet rs = s.executeQuery("EXPLAIN QUERY PLAN " + SqlTradeStore.TOTALS.replace("?", "5"))) {
                while (rs.next()) {
                    plan.append(rs.getString("detail")).append('\n');
                }
            }
            assertTrue(plan.toString().contains("USING COVERING INDEX tx_journal_totals (created_at>?)"), plan.toString());
        }
    }

    @Test
    void v5DatabaseKeepsItsDataAndIsBackedUp() throws Exception {
        try (Connection c = open(dir.resolve("data.db"))) {
            try (Statement s = c.createStatement()) {
                for (String sql : Stream.of(Migrations.v1(Dialect.SQLITE), Migrations.v2(Dialect.SQLITE),
                        Migrations.v3(Dialect.SQLITE), Migrations.v4(Dialect.SQLITE),
                        Migrations.v5(Dialect.SQLITE)).flatMap(List::stream).toList()) {
                    s.execute(sql);
                }
                s.execute("CREATE TABLE schema_version(version INTEGER NOT NULL)");
                s.execute("INSERT INTO schema_version VALUES (5)");
                s.execute("INSERT INTO tx_journal(tx, player, trader, trade, state, money, created_at, updated_at)"
                        + " VALUES ('a', 'p', 't', 't', 'COMMITTED', 0, 1, 1)");
                s.execute("INSERT INTO stock_usage(scope_key, trade, used, window_start) VALUES ('k', 't', 1, 1)");
                s.execute("INSERT INTO trader_instance VALUES ('a', 't', 'w', 0, 0, 0, 0, 1)");
                s.execute("INSERT INTO price_demand VALUES ('t', 't', 0.1, 1, 1, 0.1)");
                s.execute("INSERT INTO reputation VALUES ('p', 'trader:t', 5, 1, 1, 5, 1)");
                s.execute("INSERT INTO player_contract VALUES ('p', 'c', 'b', 'ACTIVE', 1, 2, 0)");
                s.execute("INSERT INTO board_reroll VALUES ('p', 'b', 1, 2)");
            }
            run(c);
            run(c);
            assertEquals(7, Migrations.currentVersion(c, Dialect.SQLITE));
            for (String table : List.of("tx_journal", "stock_usage", "trader_instance", "price_demand", "reputation",
                    "player_contract", "board_reroll")) {
                assertEquals(1, count(c, table), table);
            }
            assertEquals(0, count(c, "stall"));
        }
        assertEquals(1, copies().size());
        assertEquals(true, copies().get(0).getFileName().toString().startsWith("data-5-"));
    }
}
