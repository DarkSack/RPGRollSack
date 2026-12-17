package com.sack.rpgroll.traders.storage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * TradeStore sobre la cola de un hilo de {@link Database}. Las escrituras salen en orden y sin esperar; un fallo se
 * apunta en consola. Las dos lecturas del arranque esperan ({@code join}); las demás devuelven el futuro.
 */
public final class SqlTradeStore implements TradeStore {

    private static final String JOURNAL_COLUMNS = "tx, player, trader, trade, state, taken, results, currency, money,"
            + " created_at, updated_at";

    private final Database db;
    private final Logger log;

    public SqlTradeStore(Database db, Logger log) {
        this.db = db;
        this.log = log;
    }

    private void write(String what, SqlWork<?> work) {
        db.submit(work).exceptionally(e -> {
            log.log(Level.SEVERE, "No se pudo guardar " + what, e);
            return null;
        });
    }

    private <T> T read(SqlWork<T> work) {
        return db.submit(work).join();
    }

    /** Espera a que salgan todas las escrituras en cola. */
    public void flush() {
        try {
            db.submit(c -> null).join();
        } catch (RuntimeException e) {
            log.log(Level.WARNING, "No se pudo vaciar la cola de la base de datos", e);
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
                    + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                i.setString(1, r.tx().toString());
                i.setString(2, r.player().toString());
                i.setString(3, r.trader());
                i.setString(4, r.trade());
                i.setString(5, r.state().name());
                i.setBytes(6, r.taken());
                i.setBytes(7, r.results());
                i.setString(8, r.currency());
                i.setDouble(9, r.money());
                i.setLong(10, r.createdAt());
                i.setLong(11, r.updatedAt());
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
        return db.submit(c -> journalQuery(c, "SELECT " + JOURNAL_COLUMNS + " FROM tx_journal WHERE tx = ?",
                ps -> ps.setString(1, tx.toString())).stream().findFirst());
    }

    @Override
    public CompletableFuture<List<JournalRow>> history(UUID player, int limit) {
        return db.submit(c -> journalQuery(c, "SELECT " + JOURNAL_COLUMNS
                + " FROM tx_journal WHERE player = ? ORDER BY created_at DESC, updated_at DESC LIMIT ?", ps -> {
            ps.setString(1, player.toString());
            ps.setInt(2, limit);
        }));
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
                            rs.getBytes(7), rs.getString(8), rs.getDouble(9), rs.getLong(10), rs.getLong(11)));
                }
            }
        }
        return out;
    }

    @Override
    public void addMail(MailRow r) {
        write("el buzón de " + r.player(), c -> {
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
        return db.submit(c -> {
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
}
