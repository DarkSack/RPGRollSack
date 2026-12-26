package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.storage.Database;
import org.bukkit.inventory.ItemStack;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/** Lo que recuerdan los indexadores (u_index_chest y u_index_link); todo corre en el hilo de la base, también pasar objetos a bytes. */
public final class FarRepository {
    /** @param seenAt cuándo tenía eso, en milisegundos */
    public record Photo(List<ItemStack> contents, long seenAt) {}

    private final Database db;
    private final Stacks stacks;

    public FarRepository(Database db, Stacks stacks) {
        this.db = db;
        this.stacks = stacks;
    }

    /** Lo que tenía cada uno en ese momento. @param has copias que nadie más toca; pueden pasar de una pila */
    public CompletableFuture<Void> photo(Map<BlockPos, List<ItemStack>> has, long now) {
        return db.transaction(c -> {
            try (PreparedStatement ps = c.prepareStatement("REPLACE INTO u_index_chest(world, x, y, z, contents, seen_at) VALUES(?,?,?,?,?,?)")) {
                for (var e : has.entrySet()) {
                    at(ps, 1, e.getKey());
                    ps.setBytes(5, write(e.getValue()));
                    ps.setLong(6, now);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return null;
        });
    }

    /** Las que haya de esos cofres. */
    public CompletableFuture<Map<BlockPos, Photo>> photos(Set<BlockPos> chests) {
        return db.submit(c -> {
            Map<BlockPos, Photo> out = new HashMap<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT contents, seen_at FROM u_index_chest WHERE world = ? AND x = ? AND y = ? AND z = ?")) {
                for (BlockPos p : chests) {
                    at(ps, 1, p);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) out.put(p, new Photo(read(rs.getBytes(1)), rs.getLong(2)));
                    }
                }
            }
            return out;
        });
    }

    /** Une esos cofres a un indexador y suelta los otros; la foto que ya no usa ninguno se borra. */
    public CompletableFuture<Void> link(UUID indexer, Map<BlockPos, List<ChunkKey>> joined, Set<BlockPos> dropped) {
        return db.transaction(c -> {
            try (PreparedStatement ps = c.prepareStatement("REPLACE INTO u_index_link(world, x, y, z, indexer, path) VALUES(?,?,?,?,?,?)")) {
                for (var e : joined.entrySet()) {
                    at(ps, 1, e.getKey());
                    ps.setString(5, indexer.toString());
                    ps.setString(6, e.getValue().stream().map(k -> k.cx() + " " + k.cz() + " " + k.world()).collect(Collectors.joining("\n")));
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            try (PreparedStatement link = c.prepareStatement("DELETE FROM u_index_link WHERE world = ? AND x = ? AND y = ? AND z = ? AND indexer = ?");
                 PreparedStatement photo = c.prepareStatement("DELETE FROM u_index_chest WHERE world = ? AND x = ? AND y = ? AND z = ?"
                         + " AND NOT EXISTS (SELECT 1 FROM u_index_link l WHERE l.world = ? AND l.x = ? AND l.y = ? AND l.z = ?)")) {
                for (BlockPos p : dropped) {
                    at(link, 1, p);
                    link.setString(5, indexer.toString());
                    link.executeUpdate();
                    at(photo, 1, p);
                    at(photo, 5, p);
                    photo.executeUpdate();
                }
            }
            return null;
        });
    }

    /** Qué cofres ve cada indexador y por dónde se llega. Antes borra lo de los que ya no están puestos. */
    public CompletableFuture<Map<UUID, Map<BlockPos, List<ChunkKey>>>> links() {
        return db.transaction(c -> {
            clean(c);
            Map<UUID, Map<BlockPos, List<ChunkKey>>> out = new HashMap<>();
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT world, x, y, z, indexer, path FROM u_index_link")) {
                while (rs.next()) {
                    out.computeIfAbsent(UUID.fromString(rs.getString(5)), k -> new HashMap<>())
                            .put(new BlockPos(rs.getString(1), rs.getInt(2), rs.getInt(3), rs.getInt(4)), path(rs.getString(6)));
                }
            }
            return out;
        });
    }

    private static void clean(Connection c) throws SQLException {
        try (Statement s = c.createStatement()) {
            s.executeUpdate("DELETE FROM u_index_link WHERE indexer NOT IN (SELECT id FROM u_device WHERE world IS NOT NULL)");
            s.executeUpdate("DELETE FROM u_index_chest WHERE NOT EXISTS (SELECT 1 FROM u_index_link l WHERE l.world = u_index_chest.world"
                    + " AND l.x = u_index_chest.x AND l.y = u_index_chest.y AND l.z = u_index_chest.z)");
        }
    }

    private static List<ChunkKey> path(String text) {
        return text.lines().map(l -> l.split(" ", 3)).map(p -> new ChunkKey(p[2], Integer.parseInt(p[0]), Integer.parseInt(p[1]))).toList();
    }

    private static void at(PreparedStatement ps, int from, BlockPos p) throws SQLException {
        ps.setString(from, p.world());
        ps.setInt(from + 1, p.x());
        ps.setInt(from + 2, p.y());
        ps.setInt(from + 3, p.z());
    }

    /** De cada objeto, uno y cuántos: el juego no sabe guardar una pila de más de 99. */
    private byte[] write(Collection<ItemStack> all) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(all.size());
            for (ItemStack s : all) {
                byte[] one = stacks.toBytes(stacks.withAmount(s, 1));
                out.writeInt(s.getAmount());
                out.writeInt(one.length);
                out.write(one);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e); // en memoria no falla
        }
        return bytes.toByteArray();
    }

    private List<ItemStack> read(byte[] bytes) {
        List<ItemStack> all = new ArrayList<>();
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            for (int n = in.readInt(); n > 0; n--) {
                int amount = in.readInt();
                byte[] one = in.readNBytes(in.readInt());
                try {
                    all.add(stacks.withAmount(stacks.fromBytes(one), amount));
                } catch (RuntimeException e) {
                    // de un plugin o una versión que ya no está: los demás se enseñan
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return all;
    }
}
