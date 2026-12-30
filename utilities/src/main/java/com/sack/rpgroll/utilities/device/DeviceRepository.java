package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.api.DeviceState;
import com.sack.rpgroll.utilities.chest.ChestLedger;
import com.sack.rpgroll.utilities.chest.ChestRepository;
import com.sack.rpgroll.utilities.storage.Database;
import com.sack.rpgroll.utilities.storage.SqlWork;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Acceso a u_device, u_device_inv, u_device_fluid y u_absorbed; todo corre en el hilo de la base. */
public final class DeviceRepository {
    private static final String COLS = "id, type, world, x, y, z, owner, access, state, data, broken";

    private final Database db;

    public DeviceRepository(Database db) {
        this.db = db;
    }

    public CompletableFuture<Void> insert(DeviceRow r) {
        return db.transaction(c -> {
            insertRow(c, r);
            return null;
        });
    }

    /**
     * Resultado de una colocación: la fila ya colocada (vacía si el UUID ligado no estaba en forma de ítem) y las filas
     * obsoletas que había en esa posición, ya en forma de ítem.
     */
    public record Placement(Optional<DeviceRow> row, List<UUID> stale) {
    }

    /** Un dispositivo nuevo en {@code r.pos()}; en la misma transacción, lo obsoleto de esa posición (ver {@link #clearStale}). */
    public CompletableFuture<Placement> placeNew(DeviceRow r) {
        return db.transaction(c -> {
            List<UUID> stale = clearStale(c, r.pos(), r.id());
            insertRow(c, r);
            return new Placement(Optional.of(r), stale);
        });
    }

    /**
     * Síncrono, dentro de la transacción de una colocación en {@code pos}: el evento de colocar acaba de comprobar que
     * {@code pos} estaba libre, así que toda fila con esa posición y otro id es obsoleta (la base iba por delante del
     * mundo). Pasa a forma de ítem con {@code broken = 0}; su contenido sigue en la base. Devuelve sus ids.
     */
    private static List<UUID> clearStale(Connection c, BlockPos pos, UUID keep) throws SQLException {
        List<UUID> stale = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id FROM u_device WHERE world = ? AND x = ? AND y = ? AND z = ? AND id <> ?")) {
            bindPos(ps, 1, pos);
            ps.setString(5, keep.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    stale.add(UUID.fromString(rs.getString(1)));
                }
            }
        }
        for (UUID id : stale) {
            unplace(c, id, pos);
        }
        return stale;
    }

    /** Compare-and-set a forma de ítem (sin posición, apagada, {@code broken = 0}) solo si sigue en {@code pos}. */
    private static int unplace(Connection c, UUID id, BlockPos pos) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE u_device SET world = NULL, x = NULL, y = NULL, z = NULL,"
                + " state = 'OFF', broken = 0, updated_at = ? WHERE id = ? AND world = ? AND x = ? AND y = ? AND z = ?")) {
            ps.setLong(1, System.currentTimeMillis());
            ps.setString(2, id.toString());
            bindPos(ps, 3, pos);
            return ps.executeUpdate();
        }
    }

    private static void insertRow(Connection c, DeviceRow r) throws SQLException {
        long now = System.currentTimeMillis();
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO u_device(" + COLS
                + ", created_at, updated_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)")) {
            ps.setString(1, r.id().toString());
            ps.setString(2, r.type());
            bindPos(ps, 3, r.pos());
            ps.setString(7, r.owner().toString());
            ps.setString(8, r.access());
            ps.setString(9, r.state().name());
            ps.setString(10, r.dataJson());
            ps.setInt(11, r.broken() ? 1 : 0);
            ps.setLong(12, now);
            ps.setLong(13, now);
            ps.executeUpdate();
        }
        writeInventory(c, r);
        writeFluids(c, r);
        writeBins(c, r);
    }

    public CompletableFuture<List<DeviceRow>> loadChunk(ChunkKey k) {
        return db.submit(c -> query(c, "world = ? AND x BETWEEN ? AND ? AND z BETWEEN ? AND ?", ps -> {
            ps.setString(1, k.world());
            ps.setInt(2, k.cx() << 4);
            ps.setInt(3, (k.cx() << 4) + 15);
            ps.setInt(4, k.cz() << 4);
            ps.setInt(5, (k.cz() << 4) + 15);
        }));
    }

    public CompletableFuture<Optional<DeviceRow>> loadById(UUID id) {
        return db.submit(c -> query(c, "id = ?", ps -> ps.setString(1, id.toString())).stream().findFirst());
    }

    /**
     * Estado, datos y acceso, e inventario reemplazado; todo en una transacción. Si el lote falla, en el mismo trabajo
     * se reintenta fila por fila, cada una en su transacción: una fila mala nunca impide guardar las demás. Devuelve
     * las filas que fallaron solas con su causa (vacío si todo se guardó).
     */
    public CompletableFuture<Map<UUID, Exception>> saveBatch(List<DeviceRow> rows) {
        return saveBatch(rows, List.of());
    }

    /** Con lo movido en los cofres del juego en la misma transacción; si falla aparte, su causa va con el id de cada cofre. */
    public CompletableFuture<Map<UUID, Exception>> saveBatch(List<DeviceRow> rows, List<ChestLedger.Row> chests) {
        return saveBatch(rows, chests, Map.of());
    }

    /** Y con el trabajo de las expansiones ({@code extra}); el que falla aparte va con su clave. */
    public CompletableFuture<Map<UUID, Exception>> saveBatch(List<DeviceRow> rows, List<ChestLedger.Row> chests,
            Map<UUID, SqlWork<Void>> extra) {
        return db.submit(c -> {
            try {
                Database.runTransaction(c, x -> {
                    for (DeviceRow r : rows) {
                        saveRow(x, r);
                    }
                    if (!chests.isEmpty()) ChestRepository.write(x, db.dialect(), chests);
                    for (SqlWork<Void> w : extra.values()) w.run(x);
                    return null;
                });
                return Map.of();
            } catch (SQLException | RuntimeException batch) {
                Map<UUID, Exception> failed = new HashMap<>();
                for (DeviceRow r : rows) {
                    try {
                        Database.runTransaction(c, x -> {
                            saveRow(x, r);
                            return null;
                        });
                    } catch (SQLException | RuntimeException e) {
                        failed.put(r.id(), e);
                    }
                }
                if (!chests.isEmpty()) {
                    try {
                        Database.runTransaction(c, x -> {
                            ChestRepository.write(x, db.dialect(), chests);
                            return null;
                        });
                    } catch (SQLException | RuntimeException e) {
                        chests.forEach(r -> failed.put(r.chest(), e));
                    }
                }
                extra.forEach((key, w) -> {
                    try {
                        Database.runTransaction(c, w);
                    } catch (SQLException | RuntimeException e) {
                        failed.put(key, e);
                    }
                });
                return failed;
            }
        });
    }

    /** Si la fila ya no existe (UPDATE de 0 filas) no se toca su inventario: la FK lo rechazaría. */
    private static void saveRow(Connection c, DeviceRow r) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE u_device SET state = ?, data = ?, access = ?, updated_at = ? WHERE id = ?")) {
            ps.setString(1, r.state().name());
            ps.setString(2, r.dataJson());
            ps.setString(3, r.access());
            ps.setLong(4, System.currentTimeMillis());
            ps.setString(5, r.id().toString());
            if (ps.executeUpdate() == 0) {
                return;
            }
        }
        // null = solo cambiaron datos, estado o acceso: lo guardado sigue valiendo
        writeInventory(c, r);
        writeFluids(c, r);
        writeBins(c, r);
        writeAbsorbed(c, r);
    }

    /** La misma pieza con otro tipo ({@code r.type()}) y todo lo que lleva {@code r}, en una transacción; falla si ya no está ahí. */
    public CompletableFuture<Void> retype(DeviceRow r) {
        return db.transaction(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE u_device SET type = ? WHERE id = ? AND world = ? AND x = ? AND y = ? AND z = ?")) {
                ps.setString(1, r.type());
                ps.setString(2, r.id().toString());
                bindPos(ps, 3, r.pos());
                if (ps.executeUpdate() == 0) throw new SQLException("no está en " + r.pos());
            }
            saveRow(c, r);
            return null;
        });
    }

    /** Solo si la fila sigue en {@code pos}: un re-ligado que llegó antes no hereda la marca de otra posición. */
    public CompletableFuture<Void> setBroken(UUID id, BlockPos pos, boolean broken) {
        return db.submit(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE u_device SET broken = ? WHERE id = ? AND world = ? AND x = ? AND y = ? AND z = ?")) {
                ps.setInt(1, broken ? 1 : 0);
                ps.setString(2, id.toString());
                bindPos(ps, 3, pos);
                ps.executeUpdate();
            }
            return null;
        });
    }

    private static void bindPos(PreparedStatement ps, int first, BlockPos p) throws SQLException {
        ps.setObject(first, p == null ? null : p.world(), java.sql.Types.VARCHAR);
        ps.setObject(first + 1, p == null ? null : p.x(), java.sql.Types.INTEGER);
        ps.setObject(first + 2, p == null ? null : p.y(), java.sql.Types.INTEGER);
        ps.setObject(first + 3, p == null ? null : p.z(), java.sql.Types.INTEGER);
    }

    /**
     * Síncrono, para usar dentro de una transacción: el dispositivo pasa a forma de ítem (sin posición, apagado) y
     * queda guardado el inventario actual.
     */
    static void toItemForm(Connection c, DeviceRow r) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE u_device SET world = NULL, x = NULL, y = NULL, z = NULL, state = 'OFF', data = ? WHERE id = ?")) {
            ps.setString(1, r.dataJson()); // lo no volcado aún (la energía) viaja con el ítem
            ps.setString(2, r.id().toString());
            ps.executeUpdate();
        }
        writeInventory(c, r);
        writeFluids(c, r);
        writeBins(c, r);
        writeAbsorbed(c, r);
    }

    /**
     * Recuperación de una fila colocada (rota u obsoleta) por un admin, o deshacer una colocación que no llegó a
     * confirmarse en el mundo: pasa a forma de ítem (sin posición, apagada, {@code broken = 0}) con su inventario
     * intacto, solo si sigue en {@code r.pos()}. false si se movió mientras tanto (entonces no hay que dar nada).
     */
    public CompletableFuture<Boolean> recoverToItemForm(DeviceRow r) {
        return db.submit(c -> unplace(c, r.id(), r.pos()) == 1);
    }

    /** Revierte una rotura: devuelve el dispositivo a su posición. Solo si sigue en forma de ítem: filas tocadas. */
    public CompletableFuture<Integer> restorePosition(UUID id, BlockPos pos) {
        return db.submit(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE u_device SET world = ?, x = ?, y = ?, z = ? WHERE id = ? AND world IS NULL")) {
                bindPos(ps, 1, pos);
                ps.setString(5, id.toString());
                return ps.executeUpdate();
            }
        });
    }

    /**
     * Coloca un dispositivo en forma de ítem; el UPDATE condicional es atómico, así que una copia del ítem solo
     * entra una vez. Sin fila si no tocó ninguna (UUID colocado en otra posición o desconocido). Si la fila ya estaba
     * en {@code pos} (la base iba por delante y el ítem vuelve a donde estaba) cuenta como colocada. En la misma
     * transacción, lo obsoleto de {@code pos} (ver {@link #clearStale}).
     */
    public CompletableFuture<Placement> placeBound(UUID id, BlockPos pos, UUID owner) {
        return db.transaction(c -> {
            List<UUID> stale = clearStale(c, pos, id);
            int n = bindToPos(c, id, pos, owner);
            Optional<DeviceRow> row = query(c, "id = ?", ps -> ps.setString(1, id.toString())).stream().findFirst();
            boolean placed = n == 1 || row.map(DeviceRow::pos).filter(pos::equals).isPresent();
            return new Placement(placed ? row : Optional.empty(), stale);
        });
    }

    /**
     * Re-liga una fila obsoleta: compare-and-set de {@code from} a {@code to} (apagada, {@code broken = 0}), solo si
     * sigue en {@code from}. Vacío si se movió mientras tanto.
     */
    public CompletableFuture<Optional<DeviceRow>> rebind(UUID id, BlockPos from, BlockPos to, UUID owner) {
        return db.transaction(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE u_device SET world = ?, x = ?, y = ?, z = ?,"
                    + " owner = ?, state = 'OFF', broken = 0, updated_at = ?"
                    + " WHERE id = ? AND world = ? AND x = ? AND y = ? AND z = ?")) {
                bindPos(ps, 1, to);
                ps.setString(5, owner.toString());
                ps.setLong(6, System.currentTimeMillis());
                ps.setString(7, id.toString());
                bindPos(ps, 8, from);
                if (ps.executeUpdate() == 0) {
                    return Optional.empty();
                }
            }
            return query(c, "id = ?", ps -> ps.setString(1, id.toString())).stream().findFirst();
        });
    }

    /** Da posición a un dispositivo en forma de ítem; filas tocadas (0 si ya tenía posición o no existe). */
    private static int bindToPos(Connection c, UUID id, BlockPos pos, UUID owner) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE u_device SET world = ?, x = ?, y = ?, z = ?, owner = ?, updated_at = ?"
                        + " WHERE id = ? AND world IS NULL")) {
            bindPos(ps, 1, pos);
            ps.setString(5, owner.toString());
            ps.setLong(6, System.currentTimeMillis());
            ps.setString(7, id.toString());
            return ps.executeUpdate();
        }
    }

    /** Resultado de {@link #claim}: la fila ya colocada en la posición pedida, salvo en {@code COPY}. */
    public record Claim(Kind kind, DeviceRow row) {
        public enum Kind { CLAIMED, CREATED, COPY }
    }

    /**
     * Un marcador con portador en {@code pos} cuya fila no salió en {@code loadChunk}. En una transacción: si la
     * fila está en forma de ítem (colocación ligada o rotura sin confirmar) se coloca en {@code pos}; si no existe
     * (inserción sin confirmar) se crea apagada y TRUSTED; si ya está en {@code pos} se devuelve tal cual; si está en
     * otra posición, el portador es una copia ({@code COPY}) y no se toca nada.
     */
    public CompletableFuture<Claim> claim(UUID id, BlockPos pos, String type, UUID owner) {
        return db.transaction(c -> {
            int n = bindToPos(c, id, pos, owner);
            Optional<DeviceRow> row = query(c, "id = ?", ps -> ps.setString(1, id.toString())).stream().findFirst();
            if (row.isEmpty()) {
                DeviceRow fresh = new DeviceRow(id, type, pos, owner, "TRUSTED", DeviceState.OFF, "{}", false,
                        Map.of());
                insertRow(c, fresh);
                return new Claim(Claim.Kind.CREATED, fresh);
            }
            return new Claim(n == 1 || pos.equals(row.get().pos()) ? Claim.Kind.CLAIMED : Claim.Kind.COPY, row.get());
        });
    }

    /** El inventario cae en cascada (exige foreign_keys = ON, que Database activa). */
    public CompletableFuture<Void> delete(UUID id) {
        return db.submit(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM u_device WHERE id = ?")) {
                ps.setString(1, id.toString());
                ps.executeUpdate();
            }
            return null;
        });
    }

    public CompletableFuture<List<DeviceRow>> byOwner(UUID owner) {
        return db.submit(c -> query(c, "owner = ?", ps -> ps.setString(1, owner.toString())));
    }

    /**
     * Los colocados de ese dueño y esos tipos, por mundo y posición, y los de {@code also} estén donde estén, sean de quien sean.
     */
    public CompletableFuture<List<DeviceRow>> byOwner(UUID owner, Set<String> types, Collection<UUID> also) {
        if (types.isEmpty() && also.isEmpty()) return CompletableFuture.completedFuture(List.of());
        List<String> args = new ArrayList<>();
        List<String> where = new ArrayList<>();
        if (!types.isEmpty()) {
            where.add("(owner = ? AND world IS NOT NULL AND type IN (" + marks(types.size()) + "))");
            args.add(owner.toString());
            args.addAll(types);
        }
        if (!also.isEmpty()) {
            where.add("id IN (" + marks(also.size()) + ")");
            also.forEach(id -> args.add(id.toString()));
        }
        return db.submit(c -> query(c, String.join(" OR ", where), ps -> {
            for (int i = 0; i < args.size(); i++) ps.setString(i + 1, args.get(i));
        }).stream().sorted(Comparator.comparing(DeviceRow::pos, Comparator.nullsLast(Comparator.comparing(BlockPos::world)
                .thenComparingInt(BlockPos::x).thenComparingInt(BlockPos::z).thenComparingInt(BlockPos::y)))).toList());
    }

    /** Los colocados de esos tipos, de quien sean. */
    public CompletableFuture<List<DeviceRow>> placed(Set<String> types) {
        if (types.isEmpty()) return CompletableFuture.completedFuture(List.of());
        List<String> all = List.copyOf(types);
        return db.submit(c -> query(c, "world IS NOT NULL AND type IN (" + marks(all.size()) + ")", ps -> {
            for (int i = 0; i < all.size(); i++) ps.setString(i + 1, all.get(i));
        }));
    }

    private static String marks(int n) { return String.join(",", Collections.nCopies(n, "?")); }

    public CompletableFuture<Integer> countByOwner(UUID owner) {
        return db.submit(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM u_device WHERE owner = ?")) {
                ps.setString(1, owner.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getInt(1);
                }
            }
        });
    }

    /** Dispositivos de ese tipo con algo en una entrada de {@code inputs} en adelante o una salida de {@code outputs} en adelante. */
    public CompletableFuture<Integer> countHidden(String type, int inputs, int outputs) {
        return db.submit(c -> {
            try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(DISTINCT d.id) FROM u_device d JOIN u_device_inv i"
                    + " ON i.device_id = d.id WHERE d.type = ? AND ((i.slot >= ? AND i.slot < 6) OR (i.slot >= ? AND i.slot < 12))")) {
                ps.setString(1, type);
                ps.setInt(2, inputs);
                ps.setInt(3, 6 + outputs);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getInt(1);
                }
            }
        });
    }

    /** Lee y borra esas ranuras en una transacción; devuelve lo que había. */
    public CompletableFuture<Map<Integer, byte[]>> takeSlots(UUID id, java.util.Set<Integer> slots) {
        return db.transaction(c -> {
            Map<Integer, byte[]> out = new HashMap<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT slot, item FROM u_device_inv WHERE device_id = ?")) {
                ps.setString(1, id.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        if (slots.contains(rs.getInt(1))) out.put(rs.getInt(1), rs.getBytes(2));
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM u_device_inv WHERE device_id = ? AND slot = ?")) {
                for (int slot : out.keySet()) {
                    ps.setString(1, id.toString());
                    ps.setInt(2, slot);
                    ps.addBatch();
                }
                if (!out.isEmpty()) ps.executeBatch();
            }
            return out;
        });
    }

    public CompletableFuture<List<DeviceRow>> listBroken() {
        return db.submit(c -> query(c, "broken = 1", ps -> { }));
    }

    private interface Binder {
        void bind(PreparedStatement ps) throws SQLException;
    }

    /** Deja guardado ese inventario tocando solo los huecos que cambiaron: un cofre lleno tiene 270. Con {@code null}, nada. */
    private static void writeInventory(Connection c, DeviceRow r) throws SQLException {
        if (r.inventory() == null) {
            return;
        }
        String id = r.id().toString();
        Map<Integer, byte[]> was = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT slot, item FROM u_device_inv WHERE device_id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    was.put(rs.getInt(1), rs.getBytes(2));
                }
            }
        }
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM u_device_inv WHERE device_id = ? AND slot = ?")) {
            for (var e : was.entrySet()) {
                if (Arrays.equals(e.getValue(), r.inventory().get(e.getKey()))) continue;
                ps.setString(1, id);
                ps.setInt(2, e.getKey());
                ps.executeUpdate();
            }
        }
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO u_device_inv(device_id, slot, item) VALUES(?,?,?)")) {
            for (var e : r.inventory().entrySet()) {
                byte[] old = was.get(e.getKey());
                if (old != null && Arrays.equals(e.getValue(), old)) continue; // uno nulo tiene que fallar aquí
                ps.setString(1, id);
                ps.setInt(2, e.getKey());
                ps.setBytes(3, e.getValue());
                ps.executeUpdate();
            }
        }
    }

    /** Sustituye los fluidos guardados por los de la fila; con {@code fluids() == null} no los toca. */
    private static void writeFluids(Connection c, DeviceRow r) throws SQLException {
        if (r.fluids() == null) {
            return;
        }
        try (PreparedStatement del = c.prepareStatement("DELETE FROM u_device_fluid WHERE device_id = ?")) {
            del.setString(1, r.id().toString());
            del.executeUpdate();
        }
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO u_device_fluid(device_id, tank, fluid, amount) VALUES(?,?,?,?)")) {
            for (var e : r.fluids().entrySet()) {
                ps.setString(1, r.id().toString());
                ps.setInt(2, e.getKey());
                ps.setString(3, e.getValue().fluid());
                ps.setLong(4, e.getValue().amount());
                ps.executeUpdate();
            }
        }
    }

    /** Sustituye las cantidades guardadas por las de la fila; con {@code bins() == null} no las toca. */
    private static void writeBins(Connection c, DeviceRow r) throws SQLException {
        if (r.bins() == null) {
            return;
        }
        try (PreparedStatement del = c.prepareStatement("DELETE FROM u_device_bin WHERE device_id = ?")) {
            del.setString(1, r.id().toString());
            del.executeUpdate();
        }
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO u_device_bin(device_id, bin, item, amount) VALUES(?,?,?,?)")) {
            for (var e : r.bins().entrySet()) {
                ps.setString(1, r.id().toString());
                ps.setInt(2, e.getKey());
                ps.setBytes(3, e.getValue().item());
                ps.setLong(4, e.getValue().amount());
                ps.executeUpdate();
            }
        }
    }

    private static Map<Integer, DeviceRow.BinAmount> bins(Connection c, UUID id) throws SQLException {
        Map<Integer, DeviceRow.BinAmount> out = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT bin, item, amount FROM u_device_bin WHERE device_id = ?")) {
            ps.setString(1, id.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.put(rs.getInt(1), new DeviceRow.BinAmount(rs.getBytes(2), rs.getLong(3)));
                }
            }
        }
        return out;
    }

    /** Saca hasta {@code max} de un compartimento de un dispositivo que no está cargado; cuánto salió. */
    public CompletableFuture<Integer> takeBin(UUID id, int bin, int max) {
        return db.transaction(c -> {
            DeviceRow.BinAmount has = bins(c, id).get(bin);
            int out = has == null ? 0 : (int) Math.min(Math.max(0, max), has.amount());
            if (out == 0) {
                return 0;
            }
            boolean all = out == has.amount();
            try (PreparedStatement ps = c.prepareStatement(all ? "DELETE FROM u_device_bin WHERE device_id = ? AND bin = ?"
                    : "UPDATE u_device_bin SET amount = amount - ? WHERE device_id = ? AND bin = ?")) {
                int i = 1;
                if (!all) ps.setLong(i++, out);
                ps.setString(i++, id.toString());
                ps.setInt(i, bin);
                ps.executeUpdate();
            }
            return out;
        });
    }

    private static void writeAbsorbed(Connection c, DeviceRow r) throws SQLException {
        if (r.absorbed().isEmpty()) {
            return;
        }
        try (PreparedStatement ps = c.prepareStatement("REPLACE INTO u_absorbed(entity, absorbed_at) VALUES(?,?)")) {
            for (UUID id : r.absorbed()) {
                ps.setString(1, id.toString());
                ps.setLong(2, System.currentTimeMillis());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /** Las entidades que ya están dentro de una máquina. */
    public CompletableFuture<Set<UUID>> absorbed() {
        return db.submit(c -> {
            Set<UUID> out = new HashSet<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT entity FROM u_absorbed"); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(UUID.fromString(rs.getString(1)));
            }
            return out;
        });
    }

    /**
     * Olvida las recogidas en esta sesión hace más de una hora, muy por encima del autoguardado del mundo, y las de antes
     * de {@code sessionStart} hace más de treinta días: tras una caída, su chunk puede tardar en volver a cargarse.
     */
    public CompletableFuture<Void> forgetAbsorbed(long sessionStart, long now) {
        return db.submit(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM u_absorbed WHERE absorbed_at < ? OR (absorbed_at >= ? AND absorbed_at < ?)")) {
                ps.setLong(1, now - 30L * 86_400_000L);
                ps.setLong(2, sessionStart);
                ps.setLong(3, now - 3_600_000L);
                ps.executeUpdate();
            }
            return null;
        });
    }

    private static Map<Integer, DeviceRow.FluidAmount> fluids(Connection c, UUID id) throws SQLException {
        Map<Integer, DeviceRow.FluidAmount> out = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT tank, fluid, amount FROM u_device_fluid WHERE device_id = ?")) {
            ps.setString(1, id.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.put(rs.getInt(1), new DeviceRow.FluidAmount(rs.getString(2), rs.getLong(3)));
                }
            }
        }
        return out;
    }

    /** Dispositivos de ese tipo con líquido en alguno de esos depósitos (los escondidos). */
    public CompletableFuture<Integer> countHiddenFluids(String type, java.util.Set<Integer> tanks) {
        if (tanks.isEmpty()) {
            return CompletableFuture.completedFuture(0);
        }
        return db.submit(c -> {
            String in = String.join(",", java.util.Collections.nCopies(tanks.size(), "?"));
            try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(DISTINCT d.id) FROM u_device d JOIN u_device_fluid f"
                    + " ON f.device_id = d.id WHERE d.type = ? AND f.tank IN (" + in + ")")) {
                ps.setString(1, type);
                int i = 2;
                for (int t : tanks) ps.setInt(i++, t);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    return rs.getInt(1);
                }
            }
        });
    }

    private static List<DeviceRow> query(Connection c, String where, Binder b) throws SQLException {
        List<DeviceRow> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT " + COLS + " FROM u_device WHERE " + where)) {
            b.bind(ps);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    UUID id = UUID.fromString(rs.getString("id"));
                    String world = rs.getString("world");
                    out.add(new DeviceRow(id, rs.getString("type"),
                            world == null ? null
                                    : new BlockPos(world, rs.getInt("x"), rs.getInt("y"), rs.getInt("z")),
                            UUID.fromString(rs.getString("owner")), rs.getString("access"),
                            DeviceState.valueOf(rs.getString("state")), rs.getString("data"),
                            rs.getInt("broken") != 0, inventory(c, id), fluids(c, id), bins(c, id), List.of()));
                }
            }
        }
        return out;
    }

    private static Map<Integer, byte[]> inventory(Connection c, UUID id) throws SQLException {
        Map<Integer, byte[]> inv = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT slot, item FROM u_device_inv WHERE device_id = ?")) {
            ps.setString(1, id.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    inv.put(rs.getInt(1), rs.getBytes(2));
                }
            }
        }
        return inv;
    }
}
