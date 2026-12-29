package com.sack.rpgroll.utilities.disk;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.DeviceRepository;
import com.sack.rpgroll.utilities.device.DeviceRow;
import com.sack.rpgroll.utilities.device.DeviceRow.BinAmount;
import com.sack.rpgroll.utilities.disk.DiskRepository.Row;
import com.sack.rpgroll.utilities.storage.CoreMigrations;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class DiskRepositoryTest {
    @TempDir Path dir;
    private Database db;
    private DiskRepository repo;
    private final UUID drive = UUID.randomUUID();
    private final UUID who = UUID.randomUUID();

    @BeforeEach void open() throws Exception {
        db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "", Logger.getAnonymousLogger(), List.of(new CoreMigrations()));
        repo = new DiskRepository(db);
    }

    @AfterEach void close() { db.close(); }

    private Row row(UUID id, Map<Integer, BinAmount> lines) { return new Row(id, "disk_16m", "llave", drive, who, null, true, lines); }

    @Test void sixtyThreeThingsComeBackWithTheirBytes() {
        UUID id = UUID.randomUUID();
        Map<Integer, BinAmount> all = new HashMap<>();
        for (int i = 0; i < 63; i++) all.put(i, new BinAmount(new byte[]{(byte) i, 0, -1, (byte) (i * 7)}, 134_217_000L + i));
        db.transaction(DiskRepository.write(List.of(row(id, all)), List.of())).join();
        Row back = repo.inside(drive).join().getFirst();
        assertEquals("disk_16m", back.type());
        assertEquals("llave", back.key());
        assertEquals(who, back.holder());
        assertEquals(63, back.lines().size());
        for (int i = 0; i < 63; i++) {
            assertArrayEquals(all.get(i).item(), back.lines().get(i).item());
            assertEquals(all.get(i).amount(), back.lines().get(i).amount());
        }
        assertEquals(id, repo.byId(id).join().orElseThrow().id());
        assertTrue(repo.byId(UUID.randomUUID()).join().isEmpty());
    }

    /** Como en cualquier guardado: si una fila no vale, las demás entran solas. */
    @Test void aBadDeviceRowDoesNotStopTheDisk() {
        DeviceRepository devices = new DeviceRepository(db);
        DeviceRow d = new DeviceRow(drive, "disk_drive", new BlockPos("w", 1, 2, 3), who, "PRIVATE", DeviceState.OFF, "{}", false, Map.of());
        devices.insert(d).join();
        UUID id = UUID.randomUUID();
        Map<Integer, byte[]> bad = new HashMap<>();
        bad.put(0, null); // la columna no lo admite
        DeviceRow broken = new DeviceRow(drive, "disk_drive", d.pos(), who, "PRIVATE", DeviceState.OFF, "{}", false, bad);
        UUID key = UUID.randomUUID();
        var failed = devices.saveBatch(List.of(broken), List.of(), Map.of(key,
                DiskRepository.write(List.of(row(id, Map.of(0, new BinAmount(new byte[]{1}, 5)))), List.of()))).join();
        assertTrue(failed.containsKey(drive));
        assertFalse(failed.containsKey(key));
        assertEquals(1, repo.inside(drive).join().size());
    }

    @Test void theSqlOfMysqlIsTheSame() {
        List<String> v7 = new CoreMigrations().versions(Dialect.MYSQL).get(6);
        assertTrue(v7.stream().anyMatch(s -> s.contains("u_disk_item") && s.contains("MEDIUMBLOB") && s.contains("ON DELETE CASCADE")));
        assertTrue(v7.stream().noneMatch(s -> s.contains(" key ") || s.contains("`")), "key es palabra reservada en MySQL");
    }
}
