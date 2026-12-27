package com.sack.rpgroll.utilities.chest;

import com.sack.rpgroll.utilities.chest.ChestLedger.Row;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.Dialect;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Lo movido en los cofres del juego (u_chest y u_chest_move); todo corre en el hilo de la base. */
public final class ChestRepository {
    /** Cuánto se recuerda un cofre que se quitó: una caída lo devuelve, pero su chunk puede tardar en cargarse. */
    private static final long GONE = 30L * 86_400_000L;

    private final Database db;

    /**
     * @param gone     se rompió o lo quitaron; solo cuenta si una caída lo devuelve, y entonces trae su marca
     * @param complete si está desde la primera tanda: un cofre sin marca es entonces este, de antes de marcarlo
     */
    public record History(UUID chest, BlockPos pos, boolean gone, boolean complete, List<Row> rows) {
        public History {
            rows = List.copyOf(rows);
        }
    }

    public ChestRepository(Database db) {
        this.db = db;
    }

    /** Dentro de la transacción de quien llama. Repetir una tanda la deja igual. */
    public static void write(Connection c, Dialect dialect, List<Row> rows) throws SQLException {
        try (PreparedStatement chest = c.prepareStatement(dialect.insertIgnore() + " INTO u_chest(id, world, x, y, z) VALUES(?,?,?,?,?)");
             PreparedStatement move = c.prepareStatement(
                     "REPLACE INTO u_chest_move(chest, seq, item_hash, item, amount, at) VALUES(?,?,?,?,?,?)")) {
            long now = System.currentTimeMillis();
            for (Row r : rows) {
                chest.setString(1, r.chest().toString());
                chest.setString(2, r.pos().world());
                chest.setInt(3, r.pos().x());
                chest.setInt(4, r.pos().y());
                chest.setInt(5, r.pos().z());
                chest.executeUpdate();
                for (var e : r.net().entrySet()) {
                    byte[] item = Base64.getDecoder().decode(e.getKey());
                    move.setString(1, r.chest().toString());
                    move.setLong(2, r.seq());
                    move.setString(3, hash(item));
                    move.setBytes(4, item);
                    move.setInt(5, e.getValue());
                    move.setLong(6, now);
                    move.addBatch();
                }
            }
            move.executeBatch();
        }
    }

    /** Los que siguen en ese chunk y, estén donde estén, los de {@code marked}; sin los que ya no tienen nada que contar. */
    public CompletableFuture<Map<UUID, History>> load(ChunkKey k, Set<UUID> marked) {
        return db.submit(c -> {
            Map<UUID, History> out = new HashMap<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT id FROM u_chest WHERE world = ? AND x BETWEEN ? AND ? AND z BETWEEN ? AND ? AND gone_at IS NULL")) {
                ps.setString(1, k.world());
                ps.setInt(2, k.cx() << 4);
                ps.setInt(3, (k.cx() << 4) + 15);
                ps.setInt(4, k.cz() << 4);
                ps.setInt(5, (k.cz() << 4) + 15);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) read(c, UUID.fromString(rs.getString(1)), out);
                }
            }
            for (UUID id : marked) if (!out.containsKey(id)) read(c, id, out);
            return out;
        });
    }

    private static void read(Connection c, UUID id, Map<UUID, History> out) throws SQLException {
        TreeMap<Long, Map<String, Integer>> batches = new TreeMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT seq, item, amount FROM u_chest_move WHERE chest = ?")) {
            ps.setString(1, id.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    batches.computeIfAbsent(rs.getLong(1), k -> new HashMap<>())
                            .put(Base64.getEncoder().encodeToString(rs.getBytes(2)), rs.getInt(3));
                }
            }
        }
        if (batches.isEmpty()) return;
        try (PreparedStatement ps = c.prepareStatement("SELECT world, x, y, z, gone_at FROM u_chest WHERE id = ?")) {
            ps.setString(1, id.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return;
                BlockPos pos = new BlockPos(rs.getString(1), rs.getInt(2), rs.getInt(3), rs.getInt(4));
                rs.getLong(5);
                boolean gone = !rs.wasNull();
                List<Row> rows = new ArrayList<>();
                batches.forEach((seq, net) -> rows.add(new Row(id, pos, seq, net)));
                out.put(id, new History(id, pos, gone, batches.firstKey() == 1, rows));
            }
        }
    }

    /** Se quitó en ese momento o, con null, ha vuelto. */
    public CompletableFuture<Void> gone(UUID chest, Long when) {
        return db.submit(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE u_chest SET gone_at = ? WHERE id = ?")) {
                if (when == null) ps.setNull(1, java.sql.Types.BIGINT); else ps.setLong(1, when);
                ps.setString(2, chest.toString());
                ps.executeUpdate();
            }
            return null;
        });
    }

    /** El cofre ya está guardado en el mundo con esas tandas. @param before solo las de antes de ese momento */
    public CompletableFuture<Void> forget(UUID chest, long upto, long before) {
        return db.transaction(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM u_chest_move WHERE chest = ? AND seq <= ? AND at < ?")) {
                ps.setString(1, chest.toString());
                ps.setLong(2, upto);
                ps.setLong(3, before);
                ps.executeUpdate();
            }
            clean(c);
            return null;
        });
    }

    /** Los chunks con algún cofre que comparar al cargarlos. */
    public CompletableFuture<Set<ChunkKey>> chunks() {
        return db.submit(c -> {
            Set<ChunkKey> out = new HashSet<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT world, x, z FROM u_chest WHERE gone_at IS NULL"); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(new ChunkKey(rs.getString(1), rs.getInt(2) >> 4, rs.getInt(3) >> 4));
            }
            return out;
        });
    }

    /** Olvida los que se quitaron hace más de treinta días. Los demás esperan a que se carguen: su marca aún puede hacer falta. */
    public CompletableFuture<Void> purge(long now) {
        return db.transaction(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM u_chest_move WHERE chest IN (SELECT id FROM u_chest WHERE gone_at < ?)")) {
                ps.setLong(1, now - GONE);
                ps.executeUpdate();
            }
            clean(c);
            return null;
        });
    }

    private static void clean(Connection c) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM u_chest WHERE id NOT IN (SELECT chest FROM u_chest_move)")) {
            ps.executeUpdate();
        }
    }

    private static String hash(byte[] item) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(item));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // toda JVM lo trae
        }
    }
}
