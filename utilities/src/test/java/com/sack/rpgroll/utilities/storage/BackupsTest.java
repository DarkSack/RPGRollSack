package com.sack.rpgroll.utilities.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class BackupsTest {
    @TempDir Path dir;

    @Test void backupWritesAReadableSqliteCopy() throws Exception {
        Files.writeString(dir.resolve("config.yml"), "language: es\n");
        Database db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "",
                Logger.getAnonymousLogger(), List.of(new CoreMigrations()));
        try {
            Path copy = Backups.backup(db, dir.resolve("backups"), dir, "mysqldump").join();

            assertTrue(Files.isRegularFile(copy));
            try (var c = DriverManager.getConnection("jdbc:sqlite:" + copy);
                    var rs = c.createStatement().executeQuery(
                            "SELECT name FROM sqlite_master WHERE name = 'u_device'")) {
                assertTrue(rs.next(), "la copia debe tener u_device");
            }
            String stamp = copy.getFileName().toString().replace(".db", "");
            assertTrue(Files.isRegularFile(dir.resolve("backups").resolve(stamp).resolve("config/config.yml")));
        } finally {
            db.close();
        }
    }

    @Test void pendingRestoreSwapsTheFileAndKeepsTheOld() throws Exception {
        Files.writeString(dir.resolve("data.db"), "viejo");
        Files.createDirectories(dir.resolve("backups"));
        Files.writeString(dir.resolve("backups/20260101-000000.db"), "nuevo");

        Backups.scheduleRestore(dir, "20260101-000000");
        assertTrue(Backups.applyPendingRestore(dir, Logger.getAnonymousLogger()));

        assertEquals("nuevo", Files.readString(dir.resolve("data.db")));
        assertFalse(Files.exists(dir.resolve("data.db.restore-tmp")));
        assertFalse(Files.exists(dir.resolve("restore.pending")));
        try (Stream<Path> s = Files.list(dir.resolve("backups"))) {
            Path old = s.filter(p -> p.getFileName().toString().startsWith("antes-de-restaurar-")).findFirst()
                    .orElseThrow();
            assertEquals("viejo", Files.readString(old));
        }
    }

    @Test void scheduleRestoreRejectsPathTraversal() {
        assertThrows(IllegalArgumentException.class, () -> Backups.scheduleRestore(dir, "../data"));
    }

    @Test void failedRestoreKeepsTheOriginalAndAsksToDisable() throws Exception {
        Files.writeString(dir.resolve("data.db"), "viejo");
        Files.createDirectories(dir.resolve("backups"));
        Files.writeString(dir.resolve("backups/20260101-000000.db"), "nuevo");
        // El temporal no se puede escribir: un directorio con algo dentro ocupa su nombre.
        Files.createDirectories(dir.resolve("data.db.restore-tmp/x"));

        Backups.scheduleRestore(dir, "20260101-000000");
        assertFalse(Backups.applyPendingRestore(dir, Logger.getAnonymousLogger()));

        assertEquals("viejo", Files.readString(dir.resolve("data.db")));
        assertTrue(Files.exists(dir.resolve("restore.pending"))); // se reintenta en el próximo arranque
    }

    @Test void restoreOnlyAppliesToTheDefaultSqliteFile() throws Exception {
        Database main = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "",
                Logger.getAnonymousLogger(), List.of(new CoreMigrations()));
        Database other = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("otra.db"), "", "",
                Logger.getAnonymousLogger(), List.of(new CoreMigrations()));
        try {
            assertTrue(Backups.restorable(main, dir));
            assertFalse(Backups.restorable(other, dir));
        } finally {
            main.close();
            other.close();
        }
    }
}
