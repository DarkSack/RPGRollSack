package com.sack.rpgroll.dungeons.natural.site;

import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SiteStoreTest {

    private static final UUID WORLD = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @TempDir
    Path folder;

    private SiteStore store() {
        return new SiteStore(folder, Runnable::run, Logger.getLogger("test"));
    }

    @Test
    void keyRoundTrips() {
        SiteKey key = SiteKey.of(WORLD, new BoundingBox(-10.5, 40, 3, 5, 60, 20));

        assertEquals(new SiteKey(WORLD, -11, 40, 3), key);
        assertEquals(Optional.of(key), SiteKey.parse(key.asString()));
        assertEquals(Optional.empty(), SiteKey.parse("basura"));
        assertEquals(Optional.empty(), SiteKey.parse(WORLD + ":1,2"));
    }

    @Test
    void recordRoundTrips() {
        SiteKey key = new SiteKey(WORLD, 100, 50, -200);
        SiteStore first = store();
        SiteRecord record = first.getOrCreate(key, "forgotten_crypt");
        record.markCleared(123);
        record.containers().add(SiteRecord.pack(101, 51, -199));
        record.containers().add(SiteRecord.pack(102, 51, -199));
        record.scannedChunks().add(42L);
        first.markDirty(key);
        first.flush();

        SiteRecord loaded = store().get(key).orElseThrow();

        assertEquals("forgotten_crypt", loaded.naturalId());
        assertTrue(loaded.cleared());
        assertEquals(123, loaded.clearedAt());
        assertEquals(Set.of(SiteRecord.pack(101, 51, -199), SiteRecord.pack(102, 51, -199)), loaded.containers());
        assertEquals(Set.of(42L), loaded.scannedChunks());
    }

    @Test
    void dirtyWorldsAreSavedInTheBackground() {
        SiteKey key = new SiteKey(WORLD, 1, 2, 3);
        SiteStore first = store();
        first.getOrCreate(key, "a").markCleared(5);
        first.markDirty(key);

        first.saveDirty();

        assertTrue(store().get(key).orElseThrow().cleared());
    }

    @Test
    void unknownKeyIsEmpty() {
        assertEquals(Optional.empty(), store().get(new SiteKey(WORLD, 0, 0, 0)));
    }

    @Test
    void clearedCountPerNatural() {
        SiteStore store = store();
        store.getOrCreate(new SiteKey(WORLD, 0, 0, 0), "a").markCleared(1);
        store.getOrCreate(new SiteKey(WORLD, 1, 0, 0), "a").markCleared(1);
        store.getOrCreate(new SiteKey(WORLD, 2, 0, 0), "b").markCleared(1);
        store.getOrCreate(new SiteKey(WORLD, 3, 0, 0), "a");

        assertEquals(2, store.clearedCount("a"));
        assertEquals(1, store.clearedCount("b"));
        assertEquals(0, store.clearedCount("c"));
    }

    @Test
    void rearmClearsTheFlag() {
        SiteRecord record = store().getOrCreate(new SiteKey(WORLD, 0, 0, 0), "a");
        record.markCleared(9);
        record.rearm();

        assertFalse(record.cleared());
    }

    @Test
    void brokenFileIsSetAside() throws Exception {
        Files.writeString(folder.resolve(WORLD + ".yml"), "sites: [ {roto");

        assertEquals(Optional.empty(), store().get(new SiteKey(WORLD, 0, 0, 0)));
        assertTrue(Files.exists(folder.resolve(WORLD + ".yml.roto")));
        assertFalse(Files.exists(folder.resolve(WORLD + ".yml")));
    }

    @Test
    void packedPositionRoundTrips() {
        long packed = SiteRecord.pack(-30000000, -64, 29999999);

        assertEquals(-30000000, SiteRecord.unpackX(packed));
        assertEquals(-64, SiteRecord.unpackY(packed));
        assertEquals(29999999, SiteRecord.unpackZ(packed));
        assertEquals(2047, SiteRecord.unpackY(SiteRecord.pack(0, 2047, 0)));
    }
}
