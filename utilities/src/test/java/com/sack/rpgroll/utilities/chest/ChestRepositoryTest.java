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
        chests.forget(chest, 1).join();
        History h = chests.load(here, Set.of()).join().get(chest);
        assertFalse(h.complete());
        assertEquals(List.of(row(2, Map.of("iron", -4))), h.rows());
        chests.forget(chest, 2).join();
        assertEquals(Map.of(), chests.load(here, Set.of(chest)).join()); // sin historia no hay nada que recordar
    }

    @Test void theOldOnesGoExceptWhereTheWorldDoesNotSaveItself() {
        long day = 86_400_000L;
        long now = 100 * day;
        long started = now - 60_000L * 60;
        UUID other = UUID.randomUUID();
        UUID before = UUID.randomUUID();
        UUID ancient = UUID.randomUUID();
        BlockPos away = new BlockPos("quiet", 5, 64, 3);
        devices.saveBatch(List.of(), List.of(row(1, Map.of("iron", 1)), row(2, Map.of("iron", 2)), new Row(other, away, 1, Map.of("iron", 1)),
                new Row(before, new BlockPos("w", 8, 64, 3), 1, Map.of("iron", 1)),
                new Row(ancient, new BlockPos("w", 9, 64, 3), 1, Map.of("iron", 1)))).join();
        stamp(chest, 1, now - 21 * 60_000L);
        stamp(chest, 2, now - 19 * 60_000L);
        stamp(other, 1, now - 21 * 60_000L);
        stamp(before, 1, started - day);          // de antes de arrancar: su chunk puede no haberse cargado aún
        stamp(ancient, 1, started - 31 * day);
        chests.purge(started, now, 20 * 60_000L, Set.of("quiet")).join();
        Map<UUID, History> left = chests.load(here, Set.of(other)).join();
        assertEquals(Set.of(chest, other, before), left.keySet());
        assertEquals(List.of(2L), left.get(chest).rows().stream().map(Row::seq).toList());
    }

    private void stamp(UUID id, long seq, long when) {
        db.submit(c -> {
            try (var ps = c.prepareStatement("UPDATE u_chest_move SET at = ? WHERE chest = ? AND seq = ?")) {
                ps.setLong(1, when);
                ps.setString(2, id.toString());
                ps.setLong(3, seq);
                return ps.executeUpdate();
            }
        }).join();
    }
}
