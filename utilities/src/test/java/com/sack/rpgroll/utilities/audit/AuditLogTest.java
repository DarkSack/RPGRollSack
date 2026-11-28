package com.sack.rpgroll.utilities.audit;

import com.sack.rpgroll.utilities.storage.CoreMigrations;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuditLogTest {
    @TempDir Path dir;

    @Test void auditLastReturnsNewestFirst() throws Exception {
        try (Database db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("a.db"), "", "",
                Logger.getAnonymousLogger(), List.of(new CoreMigrations()))) {
            AuditLog a = new AuditLog(db);
            a.record("admin", "give", "Steve", "x1");
            a.record("admin", "wipe", "Alex", "x2");
            a.record("system", "anomaly", "d1", "x3");
            List<String> last = a.last(2).join(); // la cola de un solo hilo garantiza que los record ya corrieron
            assertEquals(2, last.size());
            assertTrue(last.get(0).contains("anomaly") && last.get(1).contains("wipe"));
        }
    }
}
