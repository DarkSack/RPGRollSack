package com.sack.rpgroll.utilities.disk;

import com.sack.rpgroll.utilities.device.DeviceRow.BinAmount;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.SqlWork;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Los discos (u_disk) y lo que guardan (u_disk_item). Todo corre en el hilo de la base. */
public final class DiskRepository {
    /**
     * @param drive  la unidad donde está; null si está fuera
     * @param holder quién fue el último en tenerlo, o null
     * @param lostAt cuándo se le vio destruirse, o null
     * @param whole  si {@code lines} es todo lo que guarda; si no, solo lo que cambia
     * @param lines  cada línea; con null, se borra
     */
    public record Row(UUID id, String type, String key, UUID drive, UUID holder, Long lostAt, boolean whole, Map<Integer, BinAmount> lines) {}

    private final Database db;

    public DiskRepository(Database db) { this.db = db; }

    public CompletableFuture<Optional<Row>> byId(UUID id) { return db.submit(c -> read(c, "id = ?", id).stream().findFirst()); }

    /** Los que están puestos en esa unidad. */
    public CompletableFuture<List<Row>> inside(UUID drive) { return db.submit(c -> read(c, "drive = ?", drive)); }

    /** Los que esa persona fue la última en tener. */
    public CompletableFuture<List<Row>> heldBy(UUID who) { return db.submit(c -> read(c, "holder = ?", who)); }

    /** Borra los que se perdieron antes de ese momento, menos esos; cuántos. */
    public CompletableFuture<Integer> forgetLost(long before, Collection<UUID> but) {
        return db.transaction(c -> {
            List<UUID> old = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT id FROM u_disk WHERE lost_at < ? AND drive IS NULL")) {
                ps.setLong(1, before);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) old.add(id(rs.getString(1)));
                }
            }
            old.removeAll(but);
            write(List.of(), old).run(c);
            return old.size();
        });
    }

    /** Marca como perdido el de esa llave, si está fuera. */
    public CompletableFuture<Void> lost(UUID id, String key, long now) {
        return db.transaction(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE u_disk SET lost_at = ? WHERE id = ? AND lock_key = ? AND drive IS NULL")) {
                ps.setLong(1, now);
                ps.setString(2, id.toString());
                ps.setString(3, key);
                ps.executeUpdate();
            }
            return null;
        });
    }

    /** Saca y marca como perdidos los de una unidad que no está puesta en ningún sitio. */
    public CompletableFuture<Void> lostDrive(UUID drive, long now) {
        return db.transaction(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE u_disk SET drive = NULL, lost_at = ? WHERE drive = ?"
                    + " AND NOT EXISTS (SELECT 1 FROM u_device WHERE id = ? AND world IS NOT NULL)")) {
                ps.setLong(1, now);
                ps.setString(2, drive.toString());
                ps.setString(3, drive.toString());
                ps.executeUpdate();
            }
            return null;
        });
    }

    /** Para ir en la transacción de los dispositivos. */
    static SqlWork<Void> write(List<Row> rows, Collection<UUID> deleted) {
        return c -> {
            for (Row r : rows) write(c, r);
            try (PreparedStatement lines = c.prepareStatement("DELETE FROM u_disk_item WHERE disk = ?");
                 PreparedStatement ps = c.prepareStatement("DELETE FROM u_disk WHERE id = ?")) {
                for (UUID id : deleted) {
                    lines.setString(1, id.toString());
                    lines.executeUpdate();
                    ps.setString(1, id.toString());
                    ps.executeUpdate();
                }
            }
            return null;
        };
    }

    private static void write(Connection c, Row r) throws SQLException {
        // REPLACE no: borraría el disco y, con él, lo que guarda
        try (PreparedStatement ps = c.prepareStatement("UPDATE u_disk SET type = ?, lock_key = ?, drive = ?, holder = ?, lost_at = ? WHERE id = ?")) {
            fields(ps, r);
            if (ps.executeUpdate() == 0) {
                try (PreparedStatement in = c.prepareStatement("INSERT INTO u_disk(type, lock_key, drive, holder, lost_at, id) VALUES(?,?,?,?,?,?)")) {
                    fields(in, r);
                    in.executeUpdate();
                }
            }
        }
        String id = r.id().toString();
        if (r.whole()) {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM u_disk_item WHERE disk = ?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
        }
        try (PreparedStatement del = c.prepareStatement("DELETE FROM u_disk_item WHERE disk = ? AND line = ?");
             PreparedStatement put = c.prepareStatement("REPLACE INTO u_disk_item(disk, line, item, amount) VALUES(?,?,?,?)")) {
            for (var e : r.lines().entrySet()) {
                PreparedStatement ps = e.getValue() == null ? del : put;
                ps.setString(1, id);
                ps.setInt(2, e.getKey());
                if (e.getValue() != null) {
                    ps.setBytes(3, e.getValue().item());
                    ps.setLong(4, e.getValue().amount());
                }
                ps.executeUpdate();
            }
        }
    }

    private static void fields(PreparedStatement ps, Row r) throws SQLException {
        ps.setString(1, r.type());
        ps.setString(2, r.key());
        ps.setString(3, text(r.drive()));
        ps.setString(4, text(r.holder()));
        if (r.lostAt() == null) ps.setNull(5, Types.BIGINT); else ps.setLong(5, r.lostAt());
        ps.setString(6, r.id().toString());
    }

    private static String text(UUID id) { return id == null ? null : id.toString(); }
    private static UUID id(String s) { return s == null ? null : UUID.fromString(s); }

    private static List<Row> read(Connection c, String where, UUID by) throws SQLException {
        List<Row> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT id, type, lock_key, drive, holder, lost_at FROM u_disk WHERE " + where);
             PreparedStatement in = c.prepareStatement("SELECT line, item, amount FROM u_disk_item WHERE disk = ?")) {
            ps.setString(1, by.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long lost = rs.getLong(6);
                    Long lostAt = rs.wasNull() ? null : lost;
                    Map<Integer, BinAmount> lines = new HashMap<>();
                    in.setString(1, rs.getString(1));
                    try (ResultSet l = in.executeQuery()) {
                        while (l.next()) lines.put(l.getInt(1), new BinAmount(l.getBytes(2), l.getLong(3)));
                    }
                    out.add(new Row(id(rs.getString(1)), rs.getString(2), rs.getString(3), id(rs.getString(4)), id(rs.getString(5)), lostAt, true, lines));
                }
            }
        }
        return out;
    }
}
