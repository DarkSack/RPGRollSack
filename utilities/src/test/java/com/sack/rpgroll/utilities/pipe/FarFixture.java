package com.sack.rpgroll.utilities.pipe;

import com.sack.rpgroll.utilities.MainQueue;
import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Device;
import com.sack.rpgroll.utilities.device.DeviceRepository;
import com.sack.rpgroll.utilities.device.DeviceRow;
import com.sack.rpgroll.utilities.index.FarChests;
import com.sack.rpgroll.utilities.index.FarRepository;
import com.sack.rpgroll.utilities.storage.CoreMigrations;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static com.sack.rpgroll.utilities.pipe.PipeFixture.*;
import static org.bukkit.Material.*;
import static org.junit.jupiter.api.Assertions.*;

/** Un indexador con un cofre cerca y otro en el chunk de al lado, y su base de datos. */
abstract class FarFixture extends IndexerFixture {
    @TempDir Path dir;
    final MainQueue main = new MainQueue(Logger.getAnonymousLogger());
    final Set<ChunkKey> unloaded = new HashSet<>();
    /** En el chunk (0, 0), con el indexador; y en el (1, 0). */
    final BlockPos near = at(1, 1, 0);
    final BlockPos far = at(20, 1, 0);
    long millis = 1_000_000;
    Database db;
    FarRepository repo;
    FarChests memory;

    @BeforeEach void open() throws Exception {
        db = Database.open(Dialect.SQLITE, "jdbc:sqlite:" + dir.resolve("data.db"), "", "", Logger.getAnonymousLogger(), List.of(new CoreMigrations()));
        row(indexer.id);
        repo = new FarRepository(db, STACKS);
        start();
        for (int x = 1; x <= 20; x++) put(PIPE, at(x, 0, 0));
        chest(near, of(STONE, 5));
        chest(far, of(IRON_INGOT, 64), null, of(IRON_INGOT, 6), of(DIRT, 1));
        nets.forget();
    }

    @AfterEach void close() { db.close(); }

    void row(UUID id) {
        new DeviceRepository(db).insert(new DeviceRow(id, "indexer", new BlockPos("w", id.hashCode(), 0, 0), OWNER, "PRIVATE", DeviceState.OFF, "{}",
                false, Map.of())).join();
    }

    void start() {
        memory = new FarChests(repo, repo.links().join(), nets, chests, STACKS, STACKS::kind, k -> !unloaded.contains(k), main, () -> millis);
        chests.leaving(memory::onUnload, memory::onBoxUnload);
    }

    void unload(BlockPos p) {
        chests.onUnload(p.chunk());
        unloaded.add(p.chunk());
        for (int x = 16; x <= 20; x++) grid.deactivate(grid.at(at(x, 0, 0)));
    }

    void load(BlockPos p) {
        unloaded.remove(p.chunk());
        chests.onChunk(p.chunk(), false);
        for (int x = 16; x <= 20; x++) put(PIPE, at(x, 0, 0));
        nets.forget();
    }

    void look(Device d) {
        millis += 5_000;
        memory.tick(d);
    }
}
