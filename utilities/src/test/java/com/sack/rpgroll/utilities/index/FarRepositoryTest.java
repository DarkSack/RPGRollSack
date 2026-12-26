package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.DeviceRepository;
import com.sack.rpgroll.utilities.device.DeviceRow;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.index.FarRepository.Photo;
import com.sack.rpgroll.utilities.storage.CoreMigrations;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class FarRepositoryTest {
    @TempDir Path dir;
    private final FakeStacks stacks = new FakeStacks();
    private Database db;
    private FarRepository repo;
    private final UUID a = UUID.randomUUID();
    private final UUID b = UUID.randomUUID();
    private final BlockPos chest = new BlockPos("w", 5, 64, 3);
    private final BlockPos other = new BlockPos("mundo raro, con «cosas»", -5, -64, 30_000_000);
    private final List<ChunkKey> way = List.of(new ChunkKey("w", 0, 0), new ChunkKey("mundo raro, con «cosas»", -1, 7));

    @BeforeEach void open() throws Exception {
        db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "", Logger.getAnonymousLogger(), List.of(new CoreMigrations()));
        repo = new FarRepository(db, stacks);
        DeviceRepository devices = new DeviceRepository(db);
        for (UUID id : List.of(a, b)) {
            devices.insert(new DeviceRow(id, "indexer", new BlockPos("w", id == a ? 1 : 2, 0, 0), UUID.randomUUID(), "PRIVATE", DeviceState.OFF, "{}",
                    false, Map.of())).join();
        }
    }

    @AfterEach void close() { db.close(); }

    private List<String> kinds(Photo p) { return p.contents().stream().map(s -> s.getAmount() + " " + stacks.kind(s)).toList(); }

    private int rows(String table) {
        return db.submit(c -> {
            try (var s = c.createStatement(); var rs = s.executeQuery("SELECT COUNT(*) FROM " + table)) {
                rs.next();
                return rs.getInt(1);
            }
        }).join();
    }

    @Test void whatAChestHadComesBack() {
        List<ItemStack> all = new ArrayList<>();
        for (int i = 0; i < 53; i++) all.add(stacks.of("STONE#" + i, 64));
        all.add(stacks.of("DIRT", 100_000));
        repo.photo(Map.of(chest, all, other, List.of()), 77).join();
        Map<BlockPos, Photo> back = repo.photos(Set.of(chest, other, new BlockPos("w", 1, 1, 1))).join();
        assertEquals(Set.of(chest, other), back.keySet());
        assertEquals(77, back.get(chest).seenAt());
        assertEquals(54, back.get(chest).contents().size());
        assertEquals("100000 DIRT", kinds(back.get(chest)).getLast());
        repo.photo(Map.of(chest, List.of(stacks.of("SAND", 3))), 99).join();
        assertEquals(List.of("3 SAND"), kinds(repo.photos(Set.of(chest)).join().get(chest)));
    }

    /** Un objeto de un plugin que ya no está no se lleva por delante a los demás. */
    @Test void oneThatCannotBeReadIsSkipped() {
        repo.photo(Map.of(chest, List.of(stacks.of("STONE", 5), stacks.of("ROTO", 6), stacks.of("DIRT", 7))), 1).join();
        FarRepository picky = new FarRepository(db, new com.sack.rpgroll.utilities.device.Stacks() {
            @Override public boolean empty(ItemStack s) { return stacks.empty(s); }
            @Override public boolean similar(ItemStack x, ItemStack y) { return stacks.similar(x, y); }
            @Override public int maxStack(ItemStack s) { return 64; }
            @Override public ItemStack withAmount(ItemStack s, int n) { return stacks.withAmount(s, n); }
            @Override public byte[] toBytes(ItemStack s) { return stacks.toBytes(s); }
            @Override public ItemStack air() { return stacks.air(); }
            @Override public ItemStack fromBytes(byte[] bytes) {
                ItemStack s = stacks.fromBytes(bytes);
                if (stacks.kind(s).equals("ROTO")) throw new IllegalArgumentException("roto");
                return s;
            }
        });
        assertEquals(List.of("5 STONE", "7 DIRT"), kinds(picky.photos(Set.of(chest)).join().get(chest)));
    }

    @Test void whichChestsEachIndexerSees() {
        repo.link(a, Map.of(chest, way, other, way), Set.of()).join();
        repo.link(b, Map.of(chest, List.of()), Set.of()).join();
        assertEquals(Map.of(a, Map.of(chest, way, other, way), b, Map.of(chest, List.of())), repo.links().join());
        repo.photo(Map.of(chest, List.of(), other, List.of()), 1).join();
        repo.link(a, Map.of(chest, List.of(way.getFirst())), Set.of(other)).join();
        assertEquals(Map.of(chest, List.of(way.getFirst())), repo.links().join().get(a));
        assertEquals(1, rows("u_index_chest"), "la foto que ya no usa nadie se borra");
    }

    /** Lo de un indexador que se borró con el plugin parado o por un administrador. */
    @Test void whatBelongsToNoIndexerIsCleanedWhenItIsRead() {
        repo.link(a, Map.of(chest, way), Set.of()).join();
        repo.link(UUID.randomUUID(), Map.of(other, way), Set.of()).join();
        repo.photo(Map.of(chest, List.of(), other, List.of()), 1).join();
        assertEquals(Set.of(a), repo.links().join().keySet());
        assertEquals(1, rows("u_index_link"));
        assertEquals(1, rows("u_index_chest"));
    }

    /** En MySQL una clave no puede ser TEXT sin largo y una foto no cabe en un BLOB. */
    @Test void theTablesFitInMySql() {
        List<String> v5 = new CoreMigrations().versions(Dialect.MYSQL).get(4);
        assertEquals(2, v5.size());
        for (String sql : v5) {
            String keys = sql.substring(sql.indexOf("PRIMARY KEY(") + 12);
            for (String k : keys.substring(0, keys.indexOf(')')).split(", ")) assertFalse(sql.contains(k + " TEXT"), k);
        }
        assertTrue(v5.getFirst().contains("MEDIUMBLOB"));
    }
}
