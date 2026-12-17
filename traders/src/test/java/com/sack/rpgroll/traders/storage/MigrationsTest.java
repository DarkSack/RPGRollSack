package com.sack.rpgroll.traders.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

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
            assertEquals(2, Migrations.currentVersion(c, Dialect.SQLITE));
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
            assertEquals(2, Migrations.currentVersion(c, Dialect.SQLITE));
        }
        assertFalse(Files.exists(backups));
    }
}
