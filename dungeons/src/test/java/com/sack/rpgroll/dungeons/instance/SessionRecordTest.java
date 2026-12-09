package com.sack.rpgroll.dungeons.instance;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionRecordTest {

    @TempDir
    Path dir;

    private static SessionRecord record() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        return new SessionRecord(UUID.randomUUID(), "crypt", "hard", 3, List.of(a, b), 2, 1, 4, 90_000L,
                Map.of(a, 12.5, b, 3.0));
    }

    @Test
    void recordRoundTrips() throws Exception {
        SessionRecord record = record();

        record.save(dir);

        assertEquals(record, SessionRecord.load(dir.resolve(record.sessionId() + ".yml")).orElseThrow());
    }

    @Test
    void aBrokenFileIsEmpty() throws Exception {
        Path file = dir.resolve(UUID.randomUUID() + ".yml");
        Files.writeString(file, "dungeon: crypt\n");

        assertTrue(SessionRecord.load(file).isEmpty());
    }

    @Test
    void storeLoadsAllAndDeletes() {
        SessionRecordStore store = new SessionRecordStore(dir);
        SessionRecord first = record();
        SessionRecord second = record();
        store.save(first);
        store.save(second);

        store.delete(first.sessionId());

        assertEquals(List.of(second), store.loadAll());
    }
}
