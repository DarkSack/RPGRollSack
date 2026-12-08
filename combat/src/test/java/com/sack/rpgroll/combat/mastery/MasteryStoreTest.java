package com.sack.rpgroll.combat.mastery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

class MasteryStoreTest {

    @Test
    void roundTrip(@TempDir Path dir) throws Exception {
        MasteryStore store = new MasteryStore(dir);
        UUID id = UUID.randomUUID();
        assertTrue(store.load(id).isEmpty(), "sin archivo, nada");

        MasteryProfile katana = new MasteryProfile();
        katana.xp(1234.567);
        katana.rank("edge", 3);
        katana.rank("focus", 1);
        katana.resetAt(42);
        store.write(id, MasteryStore.serialize(Map.of("katana", katana, "spear", new MasteryProfile())));

        Map<String, MasteryProfile> back = store.load(id);
        assertEquals(1, back.size(), "una familia vacía no se guarda");
        assertEquals(1234.57, back.get("katana").xp(), 1e-9);
        assertEquals(Map.of("edge", 3, "focus", 1), back.get("katana").ranks());
        assertEquals(42, back.get("katana").resetAt());
    }
}
