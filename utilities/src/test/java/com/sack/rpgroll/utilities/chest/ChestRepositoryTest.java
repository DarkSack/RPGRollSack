package com.sack.rpgroll.utilities.chest;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.chest.ChestLedger.Row;
import com.sack.rpgroll.utilities.chest.ChestRepository.History;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.DeviceRepository;
import com.sack.rpgroll.utilities.device.DeviceRow;
import com.sack.rpgroll.utilities.storage.CoreMigrations;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class ChestRepositoryTest {
    @TempDir Path dir;
    Database db;
    DeviceRepository devices;
    ChestRepository chests;
    final UUID chest = UUID.randomUUID();
    final BlockPos at = new BlockPos("w", 5, 64, 3);
    final ChunkKey here = at.chunk();

    @BeforeEach void open() throws Exception {
        db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "", Logger.getAnonymousLogger(),
                List.of(new CoreMigrations()));
        devices = new DeviceRepository(db);
        chests = new ChestRepository(db);
    }

    @AfterEach void close() { db.close(); }

    private Row row(long seq, Map<String, Integer> net) { return new Row(chest, at, seq, net); }

    private static DeviceRow machine(UUID id, Map<Integer, byte[]> inv) {
        return new DeviceRow(id, "crusher", new BlockPos("w", 6, 64, 3), UUID.randomUUID(), "PRIVATE", DeviceState.OFF, "{}", false, inv);
    }

    @Test void theBatchComesBackAsItWasSent() {
        List<Row> sent = List.of(row(1, Map.of("iron", -16, "gold", 3)), row(2, Map.of("iron", 1)));
        assertEquals(Map.of(), devices.saveBatch(List.of(), sent).join());
        assertEquals(Map.of(chest, new History(chest, at, false, true, sent)), chests.load(here, Set.of()).join());
        assertEquals(Map.of(), chests.load(new ChunkKey("w", 1, 0), Set.of()).join());
        assertEquals(Set.of(chest), chests.load(new ChunkKey("w", 1, 0), Set.of(chest)).join().keySet()); // por su marca
    }

    @Test void repeatingABatchChangesNothing() {
        devices.saveBatch(List.of(), List.of(row(1, Map.of("iron", -16)))).join();
        devices.saveBatch(List.of(), List.of(row(1, Map.of("iron", -16)), row(2, Map.of("iron", -4)))).join();
        assertEquals(List.of(row(1, Map.of("iron", -16)), row(2, Map.of("iron", -4))), chests.load(here, Set.of()).join().get(chest).rows());
    }

    /** La máquina y el cofre, los dos o ninguno: con una fila imposible en el lote, lo que se reintenta aparte es cada cosa entera. */
    @Test void aBrokenRowLeavesTheOthersWhole() {
        UUID good = UUID.randomUUID();
        UUID bad = UUID.randomUUID();
        devices.insert(machine(good, Map.of())).join();
        devices.insert(new DeviceRow(bad, "crusher", new BlockPos("w", 7, 64, 3), UUID.randomUUID(), "PRIVATE", DeviceState.OFF, "{}", false, Map.of())).join();
        java.util.HashMap<Integer, byte[]> impossible = new java.util.HashMap<>();
        impossible.put(0, null);
        assertEquals(Set.of(bad), devices.saveBatch(List.of(machine(good, Map.of(0, new byte[]{1})), machine(bad, impossible)),
                List.of(row(1, Map.of("iron", -16)))).join().keySet());
        assertEquals(1, chests.load(here, Set.of()).join().get(chest).rows().size());
        assertEquals(1, devices.loadById(good).join().orElseThrow().inventory().size());
    }

    @Test void aChestThatFailsIsReportedByItsId() {
        db.submit(c -> { try (var s = c.createStatement()) { return s.executeUpdate("DROP TABLE u_chest_move"); } }).join();
        UUID good = UUID.randomUUID();
        devices.insert(machine(good, Map.of())).join();
        assertEquals(Set.of(chest), devices.saveBatch(List.of(machine(good, Map.of(0, new byte[]{1}))), List.of(row(1, Map.of("iron", -16))))
                .join().keySet());
        assertEquals(1, devices.loadById(good).join().orElseThrow().inventory().size());
    }

    @Test void theOneThatWasRemovedOnlyComesBackByItsMark() {
        devices.saveBatch(List.of(), List.of(row(1, Map.of("iron", -16)))).join();
        chests.gone(chest, 1_000L).join();
        assertEquals(Map.of(), chests.load(here, Set.of()).join());
        assertTrue(chests.load(here, Set.of(chest)).join().get(chest).gone());
        chests.gone(chest, null).join();
        assertFalse(chests.load(here, Set.of()).join().get(chest).gone());
    }

    @Test void withoutItsFirstBatchTheHistoryIsNotComplete() {
        devices.saveBatch(List.of(), List.of(row(1, Map.of("iron", -16)), row(2, Map.of("iron", -4)))).join();
        chests.forget(chest, 1, 1_000).join();                 // recientes: puede que el disco no las tenga
        assertEquals(2, chests.load(here, Set.of()).join().get(chest).rows().size());
        chests.forget(chest, 1, Long.MAX_VALUE).join();
        History h = chests.load(here, Set.of()).join().get(chest);
        assertFalse(h.complete());
        assertEquals(List.of(row(2, Map.of("iron", -4))), h.rows());
        chests.forget(chest, 2, Long.MAX_VALUE).join();
        assertEquals(Map.of(), chests.load(here, Set.of(chest)).join()); // sin historia no hay nada que recordar
    }

    @Test void onlyTheOnesRemovedLongAgoAreForgotten() {
        long day = 86_400_000L;
        UUID recent = UUID.randomUUID();
        UUID old = UUID.randomUUID();
        devices.saveBatch(List.of(), List.of(row(1, Map.of("iron", 1)), new Row(recent, new BlockPos("w", 40, 64, 3), 1, Map.of("iron", 1)),
                new Row(old, new BlockPos("w", 60, 64, 3), 1, Map.of("iron", 1)))).join();
        chests.gone(recent, 69 * day).join();
        chests.gone(old, 69 * day - 1).join();
        chests.purge(99 * day).join();
        assertEquals(Set.of(chest, recent), chests.load(here, Set.of(recent, old)).join().keySet());
        assertEquals(Set.of(here), chests.chunks().join());
    }
}
