package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.storage.CoreMigrations;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class DeviceRepositoryTest {
    @TempDir Path dir;
    Database db;
    DeviceRepository repo;

    @BeforeEach void open() throws SQLException {
        db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "", Logger.getAnonymousLogger(),
                List.of(new CoreMigrations()));
        repo = new DeviceRepository(db);
    }

    @AfterEach void close() { db.close(); }

    static DeviceRow row(UUID id, int x, Map<Integer, byte[]> inv) {
        return new DeviceRow(id, "furnace", new BlockPos("w", x, 64, 3), UUID.randomUUID(), "PRIVATE",
                DeviceState.OFF, "{\"k\":\"v\"}", false, inv);
    }

    @Test void insertThenLoadChunkRoundTrips() {
        DeviceRow r = row(UUID.randomUUID(), 5, Map.of(0, new byte[]{1}, 1, new byte[]{2, 3}));
        repo.insert(r).join();
        List<DeviceRow> got = repo.loadChunk(new ChunkKey("w", 0, 0)).join();
        assertEquals(1, got.size());
        DeviceRow g = got.get(0);
        assertEquals(r.id(), g.id());
        assertEquals(r.pos(), g.pos());
        assertEquals(r.owner(), g.owner());
        assertEquals("{\"k\":\"v\"}", g.dataJson());
        assertArrayEquals(new byte[]{2, 3}, g.inventory().get(1));
        assertEquals(2, g.inventory().size());
        assertTrue(repo.loadChunk(new ChunkKey("w", 1, 0)).join().isEmpty());
        assertTrue(repo.loadById(r.id()).join().isPresent());
    }

    @Test void saveBatchReplacesInventory() {
        UUID id = UUID.randomUUID();
        repo.insert(row(id, 5, Map.of(0, new byte[]{1}, 1, new byte[]{2}))).join();
        DeviceRow upd = new DeviceRow(id, "furnace", new BlockPos("w", 5, 64, 3), UUID.randomUUID(), "PUBLIC",
                DeviceState.ON, "{}", false, Map.of(3, new byte[]{9}));
        repo.saveBatch(List.of(upd)).join();
        DeviceRow g = repo.loadById(id).join().orElseThrow();
        assertEquals(Map.of(3, 1), Map.of(3, g.inventory().get(3).length));
        assertEquals(1, g.inventory().size());
        assertEquals("PUBLIC", g.access());
        assertEquals(DeviceState.ON, g.state());
    }

    /** Un cofre de 270 huecos se guarda cada segundo mientras alguien lo usa. */
    @Test void savingTouchesOnlyTheSlotsThatChanged() {
        UUID id = UUID.randomUUID();
        repo.insert(row(id, 5, Map.of(0, new byte[]{1}, 1, new byte[]{2}, 2, new byte[]{3}))).join();
        db.submit(c -> {
            try (var s = c.createStatement()) {
                s.execute("CREATE TABLE touched(slot INTEGER)");
                for (String when : List.of("DELETE", "UPDATE")) {
                    s.execute("CREATE TRIGGER t" + when + " AFTER " + when + " ON u_device_inv BEGIN INSERT INTO touched VALUES(OLD.slot); END");
                }
                s.execute("CREATE TRIGGER tINSERT AFTER INSERT ON u_device_inv BEGIN INSERT INTO touched VALUES(NEW.slot); END");
            }
            return null;
        }).join();
        repo.saveBatch(List.of(row(id, 5, Map.of(0, new byte[]{1}, 1, new byte[]{7}, 4, new byte[]{8})))).join();
        Map<Integer, byte[]> now = repo.loadById(id).join().orElseThrow().inventory();
        assertEquals(java.util.Set.of(0, 1, 4), now.keySet());
        assertArrayEquals(new byte[]{7}, now.get(1));
        assertEquals(List.of(1, 2, 4), db.submit(c -> {
            List<Integer> out = new java.util.ArrayList<>();
            try (var s = c.createStatement(); var rs = s.executeQuery("SELECT DISTINCT slot FROM touched ORDER BY 1")) {
                while (rs.next()) out.add(rs.getInt(1));
            }
            return out;
        }).join());
    }

    @Test void uniquePositionRejectsSecondInsert() {
        repo.insert(row(UUID.randomUUID(), 5, Map.of())).join();
        CompletionException e = assertThrows(CompletionException.class,
                () -> repo.insert(row(UUID.randomUUID(), 5, Map.of())).join());
        assertInstanceOf(SQLException.class, e.getCause());
    }

    @Test void deleteCascadesInventory() {
        UUID id = UUID.randomUUID();
        repo.insert(row(id, 5, Map.of(0, new byte[]{1}))).join();
        repo.delete(id).join();
        assertEquals(0, db.submit(c -> {
            try (var rs = c.createStatement().executeQuery("SELECT COUNT(*) FROM u_device_inv")) {
                rs.next();
                return rs.getInt(1);
            }
        }).join());
        assertTrue(repo.loadById(id).join().isEmpty());
    }

    @Test void ownerQueriesAndBroken() {
        DeviceRow r = row(UUID.randomUUID(), 5, Map.of());
        repo.insert(r).join();
        assertEquals(1, repo.countByOwner(r.owner()).join());
        assertEquals(1, repo.byOwner(r.owner()).join().size());
        assertTrue(repo.listBroken().join().isEmpty());
        repo.setBroken(r.id(), new BlockPos("w", 1, 1, 1), true).join(); // otra posición: no se toca
        assertTrue(repo.listBroken().join().isEmpty());
        repo.setBroken(r.id(), r.pos(), true).join();
        assertEquals(1, repo.listBroken().join().size());
    }

    @Test void twoItemFormRowsDoNotViolateUniquePosition() {
        for (int i = 0; i < 2; i++) {
            repo.insert(new DeviceRow(UUID.randomUUID(), "furnace", null, UUID.randomUUID(), "TRUSTED",
                    DeviceState.OFF, "{}", false, Map.of(0, new byte[]{1}))).join();
        }
        assertEquals(2, db.submit(c -> {
            try (var rs = c.createStatement().executeQuery("SELECT COUNT(*) FROM u_device WHERE world IS NULL")) {
                rs.next();
                return rs.getInt(1);
            }
        }).join());
    }

    @Test void claimCoversItsThreeCases() {
        BlockPos p = new BlockPos("w", 5, 64, 3);
        UUID owner = UUID.randomUUID();
        UUID fresh = UUID.randomUUID();
        var created = repo.claim(fresh, p, "furnace", owner).join();
        assertEquals(DeviceRepository.Claim.Kind.CREATED, created.kind());
        assertEquals(p, repo.loadById(fresh).join().orElseThrow().pos());
        assertEquals(DeviceRepository.Claim.Kind.CLAIMED, repo.claim(fresh, p, "furnace", owner).join().kind());

        UUID item = UUID.randomUUID();
        repo.insert(row(item, 7, Map.of(0, new byte[]{4}))).join();
        db.transaction(c -> {
            DeviceRepository.toItemForm(c, row(item, 7, Map.of(0, new byte[]{4})));
            return null;
        }).join();
        BlockPos q = new BlockPos("w", 8, 64, 3);
        var claimed = repo.claim(item, q, "furnace", owner).join();
        assertEquals(DeviceRepository.Claim.Kind.CLAIMED, claimed.kind());
        assertEquals(q, claimed.row().pos());
        assertArrayEquals(new byte[]{4}, claimed.row().inventory().get(0));

        assertEquals(DeviceRepository.Claim.Kind.COPY, repo.claim(item, new BlockPos("w", 9, 64, 3), "furnace", owner)
                .join().kind());
        assertEquals(q, repo.loadById(item).join().orElseThrow().pos());
    }

    @Test void countHiddenCountsDevicesNotRows() {
        // inputs 2 y outputs 1: escondidas 2-5 y 7-11
        repo.insert(row(UUID.randomUUID(), 1, Map.of(0, new byte[]{1}, 6, new byte[]{1}, 12, new byte[]{1}))).join();
        repo.insert(row(UUID.randomUUID(), 2, Map.of(3, new byte[]{1}, 4, new byte[]{1}, 9, new byte[]{1}))).join();
        repo.insert(row(UUID.randomUUID(), 3, Map.of(11, new byte[]{1}))).join();
        DeviceRow other = new DeviceRow(UUID.randomUUID(), "press", new BlockPos("w", 4, 64, 3), UUID.randomUUID(),
                "PRIVATE", DeviceState.OFF, "{}", false, Map.of(3, new byte[]{1}));
        repo.insert(other).join();
        assertEquals(2, repo.countHidden("furnace", 2, 1).join());
        assertEquals(0, repo.countHidden("furnace", 6, 6).join());
    }

    @Test void takeSlotsIsAtomic() {
        UUID id = UUID.randomUUID();
        repo.insert(row(id, 1, Map.of(0, new byte[]{1}, 3, new byte[]{7}, 9, new byte[]{8, 9}))).join();
        Map<Integer, byte[]> got = repo.takeSlots(id, java.util.Set.of(3, 4, 9)).join();
        assertEquals(java.util.Set.of(3, 9), got.keySet());
        assertArrayEquals(new byte[]{8, 9}, got.get(9));
        assertEquals(java.util.Set.of(0), repo.loadById(id).join().orElseThrow().inventory().keySet());
        assertEquals(Map.of(), repo.takeSlots(id, java.util.Set.of(3)).join()); // la segunda vez no hay nada
    }

    // --- Fase 4B-2: fluidos ---

    static DeviceRow withFluids(DeviceRow r, Map<Integer, DeviceRow.FluidAmount> fluids) {
        return new DeviceRow(r.id(), r.type(), r.pos(), r.owner(), r.access(), r.state(), r.dataJson(), r.broken(),
                r.inventory(), fluids);
    }

    @Test void fluidsRoundTrip() {
        UUID id = UUID.randomUUID();
        repo.insert(withFluids(row(id, 5, Map.of()), Map.of(0, new DeviceRow.FluidAmount("water", 500),
                3, new DeviceRow.FluidAmount("lava", 20)))).join();
        assertEquals(Map.of(0, new DeviceRow.FluidAmount("water", 500), 3, new DeviceRow.FluidAmount("lava", 20)),
                repo.loadById(id).join().orElseThrow().fluids());
        repo.saveBatch(List.of(withFluids(row(id, 5, null), Map.of(1, new DeviceRow.FluidAmount("fuel", 7))))).join();
        assertEquals(Map.of(1, new DeviceRow.FluidAmount("fuel", 7)), repo.loadById(id).join().orElseThrow().fluids());
        repo.saveBatch(List.of(row(id, 5, null))).join(); // sin fluidos: no se tocan
        assertEquals(Map.of(1, new DeviceRow.FluidAmount("fuel", 7)), repo.loadById(id).join().orElseThrow().fluids());
        assertEquals(Map.of(1, new DeviceRow.FluidAmount("fuel", 7)),
                repo.loadChunk(new ChunkKey("w", 0, 0)).join().get(0).fluids());
    }

    @Test void fluidsTravelWithItemForm() {
        UUID id = UUID.randomUUID();
        repo.insert(withFluids(row(id, 5, Map.of()), Map.of(0, new DeviceRow.FluidAmount("water", 500)))).join();
        DeviceRow broken = withFluids(row(id, 5, Map.of()), Map.of(0, new DeviceRow.FluidAmount("water", 900)));
        db.transaction(c -> { DeviceRepository.toItemForm(c, broken); return null; }).join();
        DeviceRow g = repo.loadById(id).join().orElseThrow();
        assertNull(g.pos());
        assertEquals(Map.of(0, new DeviceRow.FluidAmount("water", 900)), g.fluids());
    }

    @Test void hiddenTankSurvivesSaveAndLoad() {
        com.sack.rpgroll.utilities.api.DeviceType tank = org.mockito.Mockito.mock(com.sack.rpgroll.utilities.api.DeviceType.class);
        org.mockito.Mockito.when(tank.id()).thenReturn("furnace");
        org.mockito.Mockito.when(tank.tanks()).thenReturn(List.of(
                new com.sack.rpgroll.utilities.api.TankSpec(com.sack.rpgroll.utilities.api.FluidRole.BUFFER, 1000)));
        UUID id = UUID.randomUUID();
        repo.insert(withFluids(row(id, 5, Map.of()), Map.of(0, new DeviceRow.FluidAmount("water", 500),
                3, new DeviceRow.FluidAmount("lava", 20)))).join();
        Device d = Device.fromRow(repo.loadById(id).join().orElseThrow(), tank, new FakeStacks());
        assertEquals(1, d.fluids.size());
        d.fluids.drain(0, 100, false);
        repo.saveBatch(List.of(d.toFlushRow())).join();
        assertEquals(Map.of(0, new DeviceRow.FluidAmount("water", 400), 3, new DeviceRow.FluidAmount("lava", 20)),
                repo.loadById(id).join().orElseThrow().fluids());
    }

    @Test void migrationV2CreatesFluidTable() {
        int n = db.submit(c -> {
            try (var ps = c.prepareStatement("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name='u_device_fluid'");
                 var rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }).join();
        assertEquals(1, n);
    }

    @Test void deletingADeviceDeletesItsFluids() {
        UUID id = UUID.randomUUID();
        repo.insert(withFluids(row(id, 5, Map.of()), Map.of(0, new DeviceRow.FluidAmount("water", 500)))).join();
        repo.delete(id).join();
        int n = db.submit(c -> {
            try (var ps = c.prepareStatement("SELECT COUNT(*) FROM u_device_fluid"); var rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }).join();
        assertEquals(0, n);
    }

    // --- Fase 4D-2: entidades recogidas ---

    private static DeviceRow absorbing(UUID id, Map<Integer, byte[]> inv, UUID... entities) {
        return new DeviceRow(id, "furnace", new BlockPos("w", 5, 64, 3), UUID.randomUUID(), "PRIVATE", DeviceState.OFF, "{}", false,
                inv, null, null, List.of(entities));
    }

    @Test void absorbedEntitiesGoWithTheContent() {
        UUID id = UUID.randomUUID();
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        repo.insert(row(id, 5, Map.of())).join();
        repo.saveBatch(List.of(absorbing(id, Map.of(0, new byte[]{1}), a, b))).join();
        assertEquals(java.util.Set.of(a, b), repo.absorbed().join());
        assertEquals(1, repo.loadById(id).join().orElseThrow().inventory().size());
        assertEquals(Map.of(), repo.saveBatch(List.of(absorbing(id, Map.of(0, new byte[]{1}), a))).join()); // repetida
        assertEquals(2, repo.absorbed().join().size());
    }

    @Test void contentThatFailsLeavesNoAbsorbed() {
        UUID id = UUID.randomUUID();
        repo.insert(row(id, 5, Map.of(3, new byte[]{7}))).join();
        Map<Integer, byte[]> bad = new java.util.HashMap<>();
        bad.put(0, null); // la columna no admite nulos
        assertEquals(java.util.Set.of(id), repo.saveBatch(List.of(absorbing(id, bad, UUID.randomUUID()))).join().keySet());
        assertEquals(java.util.Set.of(), repo.absorbed().join());
        assertEquals(java.util.Set.of(3), repo.loadById(id).join().orElseThrow().inventory().keySet());
    }

    @Test void breakingTakesTheAbsorbedToo() {
        UUID id = UUID.randomUUID();
        UUID a = UUID.randomUUID();
        repo.insert(row(id, 5, Map.of())).join();
        db.transaction(c -> {
            DeviceRepository.toItemForm(c, absorbing(id, Map.of(0, new byte[]{1}), a));
            return null;
        }).join();
        assertEquals(java.util.Set.of(a), repo.absorbed().join());
    }

    /** Lo de esta sesión, una hora; lo de antes de arrancar, treinta días: su chunk puede tardar en volver a cargarse. */
    @Test void absorbedAreForgotten() {
        long hour = 3_600_000L;
        long day = 24 * hour;
        long now = 100 * day;
        long start = now - 3 * hour;
        stamp(now - 31 * day);
        UUID beforeCrash = stamp(now - 4 * hour);
        stamp(now - 2 * hour);
        UUID recent = stamp(now - hour / 2);
        repo.forgetAbsorbed(start, now).join();
        assertEquals(java.util.Set.of(beforeCrash, recent), repo.absorbed().join());
    }

    private UUID stamp(long at) {
        UUID id = UUID.randomUUID();
        db.submit(c -> {
            try (var ps = c.prepareStatement("INSERT INTO u_absorbed(entity, absorbed_at) VALUES(?,?)")) {
                ps.setString(1, id.toString());
                ps.setLong(2, at);
                return ps.executeUpdate();
            }
        }).join();
        return id;
    }

    /** Los colocados del dueño, por mundo y posición, y los de esos ids estén donde estén. */
    @Test void byOwnerAndTypes() {
        UUID owner = new UUID(0, 7);
        java.util.function.BiFunction<String, BlockPos, UUID> put = (type, p) -> {
            UUID id = UUID.randomUUID();
            repo.insert(new DeviceRow(id, type, p, owner, "TRUSTED", DeviceState.OFF, "{}", false, Map.of())).join();
            return id;
        };
        UUID b = put.apply("receiver", new BlockPos("w", 9, 1, 1));
        UUID a = put.apply("receiver", new BlockPos("w", -3, 1, 1));
        UUID c = put.apply("portal", new BlockPos("a", 50, 1, 1));
        put.apply("cable", new BlockPos("w", 1, 1, 1));
        UUID item = put.apply("receiver", null);
        put.apply("receiver", null);
        DeviceRow foreign = row(UUID.randomUUID(), 70, Map.of());
        repo.insert(foreign).join();
        assertEquals(List.of(c, a, b), repo.byOwner(owner, java.util.Set.of("receiver", "portal"), List.of()).join().stream().map(DeviceRow::id).toList());
        var all = repo.byOwner(owner, java.util.Set.of("receiver"), List.of(item, foreign.id(), a, UUID.randomUUID())).join().stream().map(DeviceRow::id).toList();
        assertEquals(4, all.size());
        assertTrue(all.containsAll(List.of(a, b, item, foreign.id())));
        assertTrue(repo.byOwner(owner, java.util.Set.of(), List.of()).join().isEmpty());
    }

    // --- Fase 6A: cantidades ---

    private static DeviceRow withBins(DeviceRow r, Map<Integer, DeviceRow.BinAmount> bins) {
        return new DeviceRow(r.id(), r.type(), r.pos(), r.owner(), r.access(), r.state(), r.dataJson(), r.broken(),
                r.inventory(), r.fluids(), bins, List.of());
    }

    private String bins(UUID id) {
        StringBuilder out = new StringBuilder();
        new java.util.TreeMap<>(repo.loadById(id).join().orElseThrow().bins())
                .forEach((bin, a) -> out.append(bin).append('=').append(a.amount()).append('x').append(new String(a.item())).append(' '));
        return out.toString().trim();
    }

    private static DeviceRow.BinAmount of(String item, long n) { return new DeviceRow.BinAmount(item.getBytes(), n); }

    @Test void binsRoundTripWithHugeAndZeroAmounts() {
        UUID id = UUID.randomUUID();
        repo.insert(withBins(row(id, 5, Map.of()), Map.of(0, of("iron", 5_000_000_000L), 2, of("gold", 0)))).join();
        assertEquals("0=5000000000xiron 2=0xgold", bins(id));
        repo.saveBatch(List.of(row(id, 5, null))).join(); // sin cantidades: no se tocan
        assertEquals("0=5000000000xiron 2=0xgold", bins(id));
        repo.saveBatch(List.of(withBins(row(id, 5, null), Map.of(1, of("coal", 3))))).join();
        assertEquals("1=3xcoal", bins(id));
        assertEquals(3, repo.loadChunk(new ChunkKey("w", 0, 0)).join().get(0).bins().get(1).amount());
    }

    @Test void binsTravelWithItemFormAndComeBack() {
        UUID id = UUID.randomUUID();
        repo.insert(withBins(row(id, 5, Map.of()), Map.of(0, of("iron", 1)))).join();
        DeviceRow broken = withBins(row(id, 5, Map.of()), Map.of(0, of("iron", 65_536)));
        db.transaction(c -> { DeviceRepository.toItemForm(c, broken); return null; }).join();
        assertEquals("0=65536xiron", bins(id));
        DeviceRow back = repo.placeBound(id, new BlockPos("w", 9, 64, 9), UUID.randomUUID()).join().row().orElseThrow();
        assertEquals(65_536, back.bins().get(0).amount());
    }

    @Test void deletingADeviceDeletesItsBins() {
        UUID id = UUID.randomUUID();
        repo.insert(withBins(row(id, 5, Map.of()), Map.of(0, of("iron", 9)))).join();
        repo.delete(id).join();
        int n = db.submit(c -> {
            try (var ps = c.prepareStatement("SELECT COUNT(*) FROM u_device_bin"); var rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }).join();
        assertEquals(0, n);
    }

    @Test void takeBinGivesWhatThereIsAndNoMore() {
        UUID id = UUID.randomUUID();
        repo.insert(withBins(row(id, 5, Map.of()), Map.of(0, of("iron", 100)))).join();
        assertEquals(64, repo.takeBin(id, 0, 64).join());
        assertEquals("0=36xiron", bins(id));
        assertEquals(0, repo.takeBin(id, 0, -5).join());
        assertEquals(36, repo.takeBin(id, 0, 64).join());
        assertEquals("", bins(id));
        assertEquals(0, repo.takeBin(id, 0, 64).join());
    }
}
