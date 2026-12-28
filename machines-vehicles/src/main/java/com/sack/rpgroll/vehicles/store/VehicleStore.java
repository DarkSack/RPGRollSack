package com.sack.rpgroll.vehicles.store;

import com.sack.rpgroll.utilities.api.UtilitiesStorage;
import com.sack.rpgroll.utilities.device.ChunkKey;
import com.sack.rpgroll.utilities.storage.SqlWork;
import com.sack.rpgroll.vehicles.store.DugLog.Lost;
import com.sack.rpgroll.vehicles.store.DugLog.Row;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.LongSupplier;

/**
 * Guarda los vehículos que cambiaron y lo picado en la misma transacción que los dispositivos de Utilities. Salvo los
 * métodos que devuelven un futuro, solo el hilo principal.
 */
public final class VehicleStore implements UtilitiesStorage.Companion {
    /** Una pérdida más vieja que esto se olvida: su chunk no se ha cargado en tres meses. */
    private static final long LOST_KEEP = 90L * 24 * 3600 * 1000 * 1000;

    /** Todo lo guardado, al arrancar. */
    public record Loaded(List<VehicleRow> vehicles, DugLog dug, PutLog puts) {}

    private record Taken(Set<UUID> vehicles, List<Row> rows, PutLog.Batch puts, long seq) {}

    private final UtilitiesStorage db;
    private final Function<UUID, VehicleRow> snapshot;
    private final DugLog dug;
    private final PutLog puts;
    private final Set<UUID> dirty = new HashSet<>();
    /** Los enviados sin respuesta; contestan en orden. */
    private final Deque<Taken> flying = new ArrayDeque<>();
    /** Los chunks de antes ya cuadrados, con el momento. */
    private final Map<ChunkKey, Long> settled = new HashMap<>();

    /** @param snapshot el vehículo como está ahora; null si ya no existe */
    public VehicleStore(UtilitiesStorage db, DugLog dug, PutLog puts, Function<UUID, VehicleRow> snapshot) {
        this.db = db;
        this.dug = dug;
        this.puts = puts;
        this.snapshot = snapshot;
    }

    /** Lee todo y abre un arranque nuevo: lo que quedó sin guardar en el anterior se apunta como perdido. */
    public static CompletableFuture<Loaded> load(UtilitiesStorage db, LongSupplier millis) {
        return db.transaction(c -> {
            List<VehicleRow> vehicles = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT id, type, owner, world, x, y, z, yaw, energy, modules, options, cargo, fluid, fluid_mb, made, made_mb, chests, mine, last_used FROM mv_vehicle");
                    ResultSet r = ps.executeQuery()) {
                while (r.next()) {
                    vehicles.add(new VehicleRow(UUID.fromString(r.getString(1)), r.getString(2), UUID.fromString(r.getString(3)), r.getString(4),
                            r.getDouble(5), r.getDouble(6), r.getDouble(7), r.getFloat(8), r.getLong(9), r.getString(10), r.getInt(11),
                            VehicleRow.unpack(r.getBytes(12)), r.getString(13), r.getLong(14), r.getString(15), r.getLong(16), r.getString(17), r.getString(18), r.getLong(19)));
                }
            } catch (IOException e) {
                throw new SQLException("Bodega ilegible", e);
            }
            List<Row> rows = new ArrayList<>();
            long start = millis.getAsLong() * 1000;
            try (PreparedStatement ps = c.prepareStatement("SELECT seq, world, x, y, z, material FROM mv_dug ORDER BY seq"); ResultSet r = ps.executeQuery()) {
                while (r.next()) {
                    rows.add(new Row(r.getLong(1), r.getString(2), r.getInt(3), r.getInt(4), r.getInt(5), r.getString(6)));
                    start = Math.max(start, r.getLong(1) + 1);
                }
            }
            List<PutLog.Put> puts = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT seq, world, x, y, z, item FROM mv_put ORDER BY seq"); ResultSet r = ps.executeQuery()) {
                while (r.next()) {
                    puts.add(new PutLog.Put(r.getLong(1), r.getString(2), r.getInt(3), r.getInt(4), r.getInt(5), r.getBytes(6)));
                    start = Math.max(start, r.getLong(1) + 1);
                }
            }
            long saved = -1;
            try (PreparedStatement ps = c.prepareStatement("SELECT seq FROM mv_saved WHERE id = 1"); ResultSet r = ps.executeQuery()) {
                if (r.next()) saved = r.getLong(1);
            }
            if (saved >= 0) {
                start = Math.max(start, saved + 1);
                run(c, "INSERT INTO mv_lost(from_seq, to_seq) VALUES (?, ?)", saved, start);
            }
            run(c, "DELETE FROM mv_lost WHERE to_seq < ?", start - LOST_KEEP);
            writeSaved(c, start);
            List<Lost> lost = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT from_seq, to_seq FROM mv_lost"); ResultSet r = ps.executeQuery()) {
                while (r.next()) lost.add(new Lost(r.getLong(1), r.getLong(2)));
            }
            return new Loaded(List.copyOf(vehicles), new DugLog(start, rows, lost, millis), new PutLog(start, puts, millis));
        });
    }

    public void changed(UUID id) {
        dirty.add(id);
    }

    @Override public boolean pending() {
        return !dirty.isEmpty() || dug.pending() || puts.pending();
    }

    @Override public SqlWork<Void> take() {
        Map<UUID, VehicleRow> rows = new LinkedHashMap<>();
        for (UUID id : dirty) {
            VehicleRow r = snapshot.apply(id);
            if (r != null) rows.put(id, r);
        }
        Taken t = new Taken(Set.copyOf(rows.keySet()), dug.take(), puts.take(), dug.last());
        dirty.clear();
        flying.add(t);
        Collection<VehicleRow> vehicles = List.copyOf(rows.values());
        return c -> {
            for (VehicleRow r : vehicles) write(c, r);
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO mv_dug(seq, world, x, y, z, material) VALUES (?, ?, ?, ?, ?, ?)")) {
                for (Row r : t.rows()) {
                    ps.setLong(1, r.seq());
                    ps.setString(2, r.world());
                    ps.setInt(3, r.x());
                    ps.setInt(4, r.y());
                    ps.setInt(5, r.z());
                    ps.setString(6, r.material());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO mv_put(seq, world, x, y, z, item) VALUES (?, ?, ?, ?, ?, ?)")) {
                for (PutLog.Put p : t.puts().added()) {
                    ps.setLong(1, p.seq());
                    ps.setString(2, p.world());
                    ps.setInt(3, p.x());
                    ps.setInt(4, p.y());
                    ps.setInt(5, p.z());
                    ps.setBytes(6, p.item());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            for (long seq : t.puts().removed()) run(c, "DELETE FROM mv_put WHERE seq = ?", seq);
            writeSaved(c, t.seq());
            return null;
        };
    }

    @Override public void done(Throwable failure) {
        Taken t = flying.remove();
        if (failure == null) {
            dug.confirmed(t.seq());
            return;
        }
        dirty.addAll(t.vehicles());
        dug.failed(t.rows());
        puts.failed(t.puts());
    }

    /** El chunk se cuadró: sus filas de antes sobran cuando el mundo lo haya guardado. */
    public void settled(ChunkKey k, long now) {
        settled.put(k, now);
    }

    /** Olvida lo que el mundo ya guardó: lo de hace más de {@code keep} ms en los mundos que se guardan solos. */
    public CompletableFuture<Void> purge(long now, long keep, List<String> autosaving) {
        List<ChunkKey> old = new ArrayList<>();
        settled.entrySet().removeIf(e -> e.getValue() < now - keep && autosaving.contains(e.getKey().world()) && old.add(e.getKey()));
        long start = dug.start(), cut = (now - keep) * 1000;
        return db.transaction(c -> {
            for (String table : List.of("mv_dug", "mv_put")) for (ChunkKey k : old) {
                run(c, "DELETE FROM " + table + " WHERE seq <= ? AND world = ? AND x >= ? AND x <= ? AND z >= ? AND z <= ?", start, k.world(),
                        k.cx() * 16, k.cx() * 16 + 15, k.cz() * 16, k.cz() * 16 + 15);
            }
            for (String table : List.of("mv_dug", "mv_put")) for (String w : autosaving) run(c, "DELETE FROM " + table + " WHERE seq > ? AND seq < ? AND world = ?", start, cut, w);
            return null;
        });
    }

    private static void write(Connection c, VehicleRow r) throws SQLException {
        try (PreparedStatement up = c.prepareStatement("UPDATE mv_vehicle SET type = ?, owner = ?, world = ?, x = ?, y = ?, z = ?, yaw = ?, energy = ?,"
                + " modules = ?, options = ?, cargo = ?, fluid = ?, fluid_mb = ?, made = ?, made_mb = ?, chests = ?, mine = ?, last_used = ? WHERE id = ?")) {
            fill(up, r);
            if (up.executeUpdate() > 0) return;
        }
        try (PreparedStatement in = c.prepareStatement("INSERT INTO mv_vehicle(type, owner, world, x, y, z, yaw, energy, modules, options, cargo, fluid, fluid_mb, made, made_mb, chests, mine, last_used, id)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            fill(in, r);
            in.executeUpdate();
        }
    }

    private static void fill(PreparedStatement ps, VehicleRow r) throws SQLException {
        ps.setString(1, r.type());
        ps.setString(2, r.owner().toString());
        if (r.world() == null) ps.setNull(3, Types.VARCHAR); else ps.setString(3, r.world());
        ps.setDouble(4, r.x());
        ps.setDouble(5, r.y());
        ps.setDouble(6, r.z());
        ps.setDouble(7, r.yaw());
        ps.setLong(8, r.energy());
        ps.setString(9, r.modules());
        ps.setInt(10, r.options());
        ps.setBytes(11, VehicleRow.pack(r.cargo()));
        if (r.fluid() == null) ps.setNull(12, Types.VARCHAR); else ps.setString(12, r.fluid());
        ps.setLong(13, r.mB());
        if (r.made() == null) ps.setNull(14, Types.VARCHAR); else ps.setString(14, r.made());
        ps.setLong(15, r.madeMb());
        if (r.chests() == null) ps.setNull(16, Types.VARCHAR); else ps.setString(16, r.chests());
        if (r.mine() == null) ps.setNull(17, Types.VARCHAR); else ps.setString(17, r.mine());
        ps.setLong(18, r.lastUsed());
        ps.setString(19, r.id().toString());
    }

    private static void writeSaved(Connection c, long seq) throws SQLException {
        if (run(c, "UPDATE mv_saved SET seq = ? WHERE id = 1", seq) == 0) run(c, "INSERT INTO mv_saved(id, seq) VALUES (1, ?)", seq);
    }

    private static int run(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            return ps.executeUpdate();
        }
    }
}
