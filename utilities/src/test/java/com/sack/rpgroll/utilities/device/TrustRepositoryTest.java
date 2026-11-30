package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.storage.CoreMigrations;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrustRepositoryTest {
    @TempDir Path dir;

    @Test void trustIsPerOwnerAndIdempotent() throws Exception {
        try (Database db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "",
                Logger.getAnonymousLogger(), List.of(new CoreMigrations()))) {
            TrustRepository t = new TrustRepository(db, Runnable::run);
            UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
            t.trust(a, b).join();
            t.trust(a, b).join();
            t.trust(c, b).join();
            assertEquals(Set.of(b), t.trusted(a).join());
            t.untrust(a, b).join();
            assertTrue(t.trusted(a).join().isEmpty());
            assertEquals(Set.of(b), t.trusted(c).join());
        }
    }

    @Test void cacheFollowsConfirmedWrites() throws Exception {
        try (Database db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("c.db"), "", "",
                Logger.getAnonymousLogger(), List.of(new CoreMigrations()))) {
            UUID a = UUID.randomUUID(), b = UUID.randomUUID();
            TrustRepository t = new TrustRepository(db, Runnable::run);
            t.loadAll().join();
            t.trust(a, b).join(); // el futuro se completa después de tocar la caché
            assertTrue(t.isTrusted(a, b));
            t.untrust(a, b).join();
            assertFalse(t.isTrusted(a, b));
        }
    }

    @Test void trustWorksWithOwnerOffline() throws Exception {
        try (Database db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("o.db"), "", "",
                Logger.getAnonymousLogger(), List.of(new CoreMigrations()))) {
            UUID owner = UUID.randomUUID(), friend = UUID.randomUUID();
            new TrustRepository(db, Runnable::run).trust(owner, friend).join();
            TrustRepository t = new TrustRepository(db, Runnable::run);
            assertFalse(t.isTrusted(owner, friend)); // antes de la carga inicial: el lado seguro
            t.loadAll().join();
            // El dueño nunca entró en esta sesión: su máquina en un chunk cargado sigue abierta a su amigo.
            assertTrue(t.isTrusted(owner, friend));
        }
    }

    @Test void everyChangeBumpsTheVersion() throws Exception {
        try (Database db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("v.db"), "", "",
                java.util.logging.Logger.getAnonymousLogger(), java.util.List.of(new CoreMigrations()))) {
            TrustRepository t = new TrustRepository(db, Runnable::run);
            UUID owner = UUID.randomUUID(), friend = UUID.randomUUID();
            long v0 = t.version();
            t.loadAll().join();
            long v1 = t.version();
            t.trust(owner, friend).join();
            long v2 = t.version();
            t.untrust(owner, friend).join();
            long v3 = t.version();
            assertTrue(v0 < v1 && v1 < v2 && v2 < v3, v0 + " " + v1 + " " + v2 + " " + v3);
        }
    }
}
