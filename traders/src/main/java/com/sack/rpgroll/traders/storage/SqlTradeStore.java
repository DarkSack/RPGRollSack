package com.sack.rpgroll.traders.storage;

import com.sack.rpgroll.traders.spawn.TraderInstance;
import com.sack.rpgroll.traders.stall.Stall;
import org.bukkit.block.BlockFace;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * TradeStore sobre la cola de un hilo de {@link Database}. Las escrituras salen en orden y sin esperar; un fallo se
 * apunta en consola. Las lecturas del arranque esperan ({@code join}); las demás devuelven el futuro.
 * <p>
 * Con la base caída lo escrito espera en memoria, en orden, y se guarda antes que nada en cuanto vuelve a responder.
 */
public final class SqlTradeStore implements TradeStore {

    private static final String JOURNAL_COLUMNS = "tx, player, trader, trade, state, taken, results, currency, money,"
            + " times, created_at, updated_at";

    private final Database db;
    private final Logger log;
    private final Queue<Write> waiting = new ConcurrentLinkedQueue<>();
    private final AtomicBoolean retrying = new AtomicBoolean();

    public SqlTradeStore(Database db, Logger log) {
        this.db = db;
        this.log = log;
    }

    private record Write(String what, SqlWork<?> work) {
    }

    private void write(String what, SqlWork<?> work) {
        waiting.add(new Write(what, work));
        retry();
    }

    /** Guarda lo que espera. Si la base está caída sigue esperando: Database ya avisó de la caída. */
    private CompletableFuture<Object> retry() {
        return db.submit(c -> {
            drain(c);
            return null;
        });
    }

    /** Hilo de la base. Un error de conexión deja la escritura en la cola; cualquier otro la descarta con aviso. */
    private void drain(Connection c) throws SQLException {
        for (Write w = waiting.peek(); w != null; w = waiting.peek()) {
            try {
                w.work().run(c);
            } catch (SQLException | RuntimeException e) {
                if (e instanceof SQLException sql && Database.isConnectionError(sql, c)) {
                    throw sql;
                }
                log.log(Level.SEVERE, "No se pudo guardar " + w.what(), e);
            }
            waiting.poll();
        }
    }

    /** Una lectura ve siempre todo lo escrito antes. */
    private <T> CompletableFuture<T> query(SqlWork<T> work) {
        return db.submit(c -> {
            drain(c);
            return work.run(c);
        });
    }

    private <T> T read(SqlWork<T> work) {
        return query(work).join();
    }

    @Override
    public boolean available() {
        if (!db.down()) {
            return true;
        }
        if (retrying.compareAndSet(false, true)) {
            retry().whenComplete((ok, error) -> retrying.set(false));
        }
        return false;
    }

    /** Espera a que salgan todas las escrituras en cola. */
    public void flush() {
        try {
            retry().join();
        } catch (RuntimeException e) {
            log.log(Level.SEVERE, "La base de datos no responde: se pierden " + waiting.size() + " escrituras", e);
        }
    }

    @Override
    public void saveJournal(JournalRow r) {
        write("la transacción " + r.tx(), c -> {
            try (PreparedStatement u = c.prepareStatement("UPDATE tx_journal SET state = ?, taken = ?, results = ?,"
                    + " currency = ?, money = ?, updated_at = ? WHERE tx = ?")) {
                u.setString(1, r.state().name());
                u.setBytes(2, r.taken());
                u.setBytes(3, r.results());
                u.setString(4, r.currency());
                u.setDouble(5, r.money());
                u.setLong(6, r.updatedAt());
                u.setString(7, r.tx().toString());
                if (u.executeUpdate() > 0) {
                    return null;
                }
            }
            try (PreparedStatement i = c.prepareStatement("INSERT INTO tx_journal(" + JOURNAL_COLUMNS
                    + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                i.setString(1, r.tx().toString());
                i.setString(2, r.player().toString());
                i.setString(3, r.trader());
                i.setString(4, r.trade());
                i.setString(5, r.state().name());
                i.setBytes(6, r.taken());
                i.setBytes(7, r.results());
                i.setString(8, r.currency());
                i.setDouble(9, r.money());
                i.setInt(10, r.times());
                i.setLong(11, r.createdAt());
                i.setLong(12, r.updatedAt());
                i.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public List<JournalRow> openJournal() {
        return read(c -> journalQuery(c, "SELECT " + JOURNAL_COLUMNS
                + " FROM tx_journal WHERE state IN ('PENDING', 'TAKEN') ORDER BY created_at", ps -> {
        }));
    }

    @Override
    public CompletableFuture<Optional<JournalRow>> journal(UUID tx) {
        return query(c -> journalQuery(c, "SELECT " + JOURNAL_COLUMNS + " FROM tx_journal WHERE tx = ?",
                ps -> ps.setString(1, tx.toString())).stream().findFirst());
    }

    @Override
    public CompletableFuture<List<JournalRow>> history(UUID player, int limit) {
        return query(c -> journalQuery(c, "SELECT " + JOURNAL_COLUMNS
                + " FROM tx_journal WHERE player = ? ORDER BY created_at DESC, updated_at DESC LIMIT ?", ps -> {
            ps.setString(1, player.toString());
            ps.setInt(2, limit);
        }));
    }

    /** Sus columnas son las del índice {@code tx_journal_totals}: con otra más, volvería a recorrer todo el diario. */
    static final String TOTALS = "SELECT trader, trade, currency, SUM(times),"
            + " SUM(CASE WHEN money > 0 THEN money ELSE 0 END), SUM(CASE WHEN money < 0 THEN -money ELSE 0 END)"
            + " FROM tx_journal WHERE state IN ('COMMITTED', 'MAILED') AND created_at >= ?"
            + " GROUP BY trader, trade, currency";

    @Override
    public CompletableFuture<List<TradeTotal>> totals(long since) {
        return query(c -> {
            List<TradeTotal> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(TOTALS)) {
                ps.setLong(1, since);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.add(new TradeTotal(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4),
                                rs.getDouble(5), rs.getDouble(6)));
                    }
                }
            }
            return out;
        });
    }

    private interface Binder {
        void bind(PreparedStatement ps) throws SQLException;
    }

    private static List<JournalRow> journalQuery(Connection c, String sql, Binder binder) throws SQLException {
        List<JournalRow> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            binder.bind(ps);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(new JournalRow(UUID.fromString(rs.getString(1)), UUID.fromString(rs.getString(2)),
                            rs.getString(3), rs.getString(4), JournalState.valueOf(rs.getString(5)), rs.getBytes(6),
                            rs.getBytes(7), rs.getString(8), rs.getDouble(9), rs.getInt(10), rs.getLong(11),
                            rs.getLong(12)));
                }
            }
        }
        return out;
    }

    @Override
    public void addMail(MailRow r) {
        write("el buzón de " + r.player(), c -> {
            // Si la conexión se cortó justo después de guardarlo, se repite la escritura: que no salga dos veces.
            try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM mailbox WHERE player = ? AND reason = ?"
                    + " AND created_at = ? AND money = ?")) {
                ps.setString(1, r.player().toString());
                ps.setString(2, r.reason());
                ps.setLong(3, r.createdAt());
                ps.setDouble(4, r.money());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return null;
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO mailbox(player, items, currency, money,"
                    + " reason, created_at) VALUES (?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, r.player().toString());
                ps.setBytes(2, r.items());
                ps.setString(3, r.currency());
                ps.setDouble(4, r.money());
                ps.setString(5, r.reason());
                ps.setLong(6, r.createdAt());
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<List<MailRow>> mail(UUID player) {
        return query(c -> {
            List<MailRow> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT id, items, currency, money, reason, created_at"
                    + " FROM mailbox WHERE player = ? ORDER BY id")) {
                ps.setString(1, player.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.add(new MailRow(rs.getLong(1), player, rs.getBytes(2), rs.getString(3), rs.getDouble(4),
                                rs.getString(5), rs.getLong(6)));
                    }
                }
            }
            return out;
        });
    }

    @Override
    public void deleteMail(long id) {
        write("el buzón (borrar " + id + ")", c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM mailbox WHERE id = ?")) {
                ps.setLong(1, id);
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public void saveUsage(UsageRow r) {
        write("los usos de " + r.tradeId(), c -> {
            try (PreparedStatement u = c.prepareStatement(
                    "UPDATE stock_usage SET used = ?, window_start = ? WHERE scope_key = ? AND trade = ?")) {
                u.setInt(1, r.used());
                u.setLong(2, r.windowStart());
                u.setString(3, r.scopeKey());
                u.setString(4, r.tradeId());
                if (u.executeUpdate() > 0) {
                    return null;
                }
            }
            try (PreparedStatement i = c.prepareStatement(
                    "INSERT INTO stock_usage(scope_key, trade, used, window_start) VALUES (?, ?, ?, ?)")) {
                i.setString(1, r.scopeKey());
                i.setString(2, r.tradeId());
                i.setInt(3, r.used());
                i.setLong(4, r.windowStart());
                i.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public List<UsageRow> allUsage() {
        return read(c -> {
            List<UsageRow> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT scope_key, trade, used, window_start FROM stock_usage");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(new UsageRow(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getLong(4)));
                }
            }
            return out;
        });
    }

    @Override
    public void deleteUsage(String scopeKey, String tradeId) {
        write("los usos (borrar " + tradeId + ")", c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM stock_usage WHERE scope_key = ? AND trade = ?")) {
                ps.setString(1, scopeKey);
                ps.setString(2, tradeId);
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public void saveInstance(TraderInstance i) {
        write("el comerciante " + i.traderId() + " de " + i.world(), c -> {
            // Primero se borra: la cola puede repetir la escritura si la conexión se cortó justo después de guardarla.
            deleteInstance(c, i.id());
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO"
                    + " trader_instance(id, trader, world, x, y, z, yaw, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, i.id().toString());
                ps.setString(2, i.traderId());
                ps.setString(3, i.world());
                ps.setDouble(4, i.x());
                ps.setDouble(5, i.y());
                ps.setDouble(6, i.z());
                ps.setDouble(7, i.yaw());
                ps.setLong(8, i.createdAt());
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public void deleteInstance(UUID id) {
        write("un comerciante quitado", c -> {
            deleteInstance(c, id);
            return null;
        });
    }

    private static void deleteInstance(Connection c, UUID id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM trader_instance WHERE id = ?")) {
            ps.setString(1, id.toString());
            ps.executeUpdate();
        }
    }

    @Override
    public List<TraderInstance> allInstances() {
        return read(c -> {
            List<TraderInstance> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT id, trader, world, x, y, z, yaw, created_at FROM trader_instance ORDER BY created_at");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(new TraderInstance(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getString(3),
                            rs.getDouble(4), rs.getDouble(5), rs.getDouble(6), rs.getFloat(7), rs.getLong(8), 0));
                }
            }
            return out;
        });
    }

    @Override
    public void saveDemand(DemandRow r) {
        write("la demanda de " + r.trade(), c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM price_demand WHERE trader = ? AND trade = ?")) {
                ps.setString(1, r.trader());
                ps.setString(2, r.trade());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO price_demand(trader, trade, value, updated_at,"
                    + " window_start, window_change) VALUES (?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, r.trader());
                ps.setString(2, r.trade());
                ps.setDouble(3, r.value());
                ps.setLong(4, r.updatedAt());
                ps.setLong(5, r.windowStart());
                ps.setDouble(6, r.windowChange());
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public List<DemandRow> allDemand() {
        return read(c -> {
            List<DemandRow> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT trader, trade, value, updated_at, window_start, window_change FROM price_demand");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(new DemandRow(rs.getString(1), rs.getString(2), rs.getDouble(3), rs.getLong(4),
                            rs.getLong(5), rs.getDouble(6)));
                }
            }
            return out;
        });
    }

    @Override
    public void saveReputation(ReputationRow r) {
        write("la reputación de " + r.player() + " con " + r.target(), c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM reputation WHERE player = ? AND target = ?")) {
                ps.setString(1, r.player().toString());
                ps.setString(2, r.target());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO reputation(player, target, points, updated_at,"
                    + " day, day_gain, greeted_day) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, r.player().toString());
                ps.setString(2, r.target());
                ps.setDouble(3, r.points());
                ps.setLong(4, r.updatedAt());
                ps.setLong(5, r.day());
                ps.setDouble(6, r.dayGain());
                ps.setLong(7, r.greetedDay());
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public List<ReputationRow> allReputation() {
        return read(c -> {
            List<ReputationRow> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT player, target, points, updated_at, day, day_gain, greeted_day FROM reputation");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(new ReputationRow(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getDouble(3),
                            rs.getLong(4), rs.getLong(5), rs.getDouble(6), rs.getLong(7)));
                }
            }
            return out;
        });
    }

    @Override
    public void saveContract(ContractRow r) {
        write("el contrato " + r.contract() + " de " + r.player(), c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM player_contract WHERE player = ? AND contract = ?")) {
                ps.setString(1, r.player().toString());
                ps.setString(2, r.contract());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO player_contract(player, contract, board, state,"
                    + " accepted_at, deadline, closed_at) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, r.player().toString());
                ps.setString(2, r.contract());
                ps.setString(3, r.board());
                ps.setString(4, r.state().name());
                ps.setLong(5, r.acceptedAt());
                ps.setLong(6, r.deadline());
                ps.setLong(7, r.closedAt());
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public List<ContractRow> allContracts() {
        return read(c -> {
            List<ContractRow> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT player, contract, board, state, accepted_at, deadline, closed_at FROM player_contract");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(new ContractRow(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getString(3),
                            ContractState.valueOf(rs.getString(4)), rs.getLong(5), rs.getLong(6), rs.getLong(7)));
                }
            }
            return out;
        });
    }

    @Override
    public void saveReroll(RerollRow r) {
        write("el sorteo de " + r.player() + " en " + r.board(), c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM board_reroll WHERE player = ? AND board = ?")) {
                ps.setString(1, r.player().toString());
                ps.setString(2, r.board());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO board_reroll(player, board, day, times) VALUES (?, ?, ?, ?)")) {
                ps.setString(1, r.player().toString());
                ps.setString(2, r.board());
                ps.setLong(3, r.day());
                ps.setInt(4, r.count());
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public List<RerollRow> allRerolls() {
        return read(c -> {
            List<RerollRow> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT player, board, day, times FROM board_reroll");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(new RerollRow(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getLong(3),
                            rs.getInt(4)));
                }
            }
            return out;
        });
    }

    @Override
    public void saveStall(Stall s) {
        write("el puesto de " + s.owner() + " en " + s.world(), c -> {
            deleteStall(c, s.id());
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO stall(id, owner, shop, world, x, y, z, yaw, chest) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, s.id().toString());
                ps.setString(2, s.owner().toString());
                ps.setString(3, s.shop() == null ? null : s.shop().toString());
                ps.setString(4, s.world());
                ps.setInt(5, s.x());
                ps.setInt(6, s.y());
                ps.setInt(7, s.z());
                ps.setDouble(8, s.yaw());
                ps.setString(9, s.chest() == null ? null : s.chest().name());
                ps.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public void deleteStall(UUID id) {
        write("la baja del puesto " + id, c -> {
            deleteStall(c, id);
            return null;
        });
    }

    private static void deleteStall(Connection c, UUID id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM stall WHERE id = ?")) {
            ps.setString(1, id.toString());
            ps.executeUpdate();
        }
    }

    @Override
    public List<Stall> allStalls() {
        return read(c -> {
            List<Stall> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT id, owner, shop, world, x, y, z, yaw, chest FROM stall");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String shop = rs.getString(3);
                    String chest = rs.getString(9);
                    out.add(new Stall(UUID.fromString(rs.getString(1)), UUID.fromString(rs.getString(2)),
                            shop == null ? null : UUID.fromString(shop), rs.getString(4), rs.getInt(5), rs.getInt(6),
                            rs.getInt(7), rs.getFloat(8), chest == null ? null : BlockFace.valueOf(chest)));
                }
            }
            return out;
        });
    }
}
