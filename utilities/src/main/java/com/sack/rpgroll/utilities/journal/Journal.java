package com.sack.rpgroll.utilities.journal;

import com.sack.rpgroll.utilities.storage.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Operaciones que tocan mundo y base a la vez: se anotan como {@code pending} dentro de la transacción y se
 * marcan {@code applied} o {@code reverted}; lo que quede pendiente se reconcilia al arrancar.
 */
public final class Journal {
    private final Database db;
    private final Logger log;
    private final Map<String, JournalHandler> handlers = new ConcurrentHashMap<>();
    private final Set<String> warnedKinds = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean reconciling = new AtomicBoolean();

    public Journal(Database db) {
        this(db, Logger.getLogger("RPGRoll-Utilities"));
    }

    public Journal(Database db, Logger log) {
        this.db = db;
        this.log = log;
    }

    public void register(JournalHandler h) {
        handlers.put(h.kind(), h);
    }

    /** Síncrono: usar dentro de {@code Database.transaction}, así se deshace con ella. Devuelve el id. */
    public long begin(Connection c, String kind, String payload) throws SQLException {
        long now = System.currentTimeMillis();
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO u_journal(kind, payload, status, created_at, updated_at) VALUES(?,?,'pending',?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, kind);
            ps.setString(2, payload);
            ps.setLong(3, now);
            ps.setLong(4, now);
            ps.executeUpdate();
            try (ResultSet k = ps.getGeneratedKeys()) {
                k.next();
                return k.getLong(1);
            }
        }
    }

    public CompletableFuture<Void> applied(long id) {
        return mark(id, "applied");
    }

    public CompletableFuture<Void> reverted(long id) {
        return mark(id, "reverted");
    }

    private CompletableFuture<Void> mark(long id, String status) {
        return db.submit(c -> {
            try (PreparedStatement ps = c.prepareStatement("UPDATE u_journal SET status=?, updated_at=? WHERE id=?")) {
                ps.setString(1, status);
                ps.setLong(2, System.currentTimeMillis());
                ps.setLong(3, id);
                ps.executeUpdate();
            }
            return null;
        });
    }

    public CompletableFuture<List<JournalEntry>> pending() {
        return db.submit(c -> {
            List<JournalEntry> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT id, kind, payload, status, created_at FROM u_journal WHERE status='pending' ORDER BY id");
                    ResultSet r = ps.executeQuery()) {
                while (r.next()) {
                    out.add(new JournalEntry(r.getLong(1), r.getString(2), r.getString(3), r.getString(4), r.getLong(5)));
                }
            }
            return out;
        });
    }

    /**
     * Resuelve los pendientes con su handler (en {@code main}); devuelve cuántos resolvió. Una sola pasada a la vez:
     * si ya hay una en marcha, devuelve 0 sin hacer nada. Una entrada que falla se queda pending y no para al resto.
     */
    public CompletableFuture<Integer> reconcileAll(Executor main) {
        if (!reconciling.compareAndSet(false, true)) {
            return CompletableFuture.completedFuture(0);
        }
        return pending().thenCompose(list -> {
            CompletableFuture<Integer> acc = CompletableFuture.completedFuture(0);
            for (JournalEntry e : list) {
                acc = acc.thenCompose(n -> resolve(e, main).handle((done, ex) -> {
                    if (ex != null) {
                        log.log(Level.WARNING, "Diario: no se pudo marcar " + e.id() + "; sigue pendiente.", ex);
                    }
                    return Boolean.TRUE.equals(done) ? n + 1 : n;
                }));
            }
            return acc;
        }).whenComplete((n, ex) -> reconciling.set(false));
    }

    private CompletableFuture<Boolean> resolve(JournalEntry e, Executor main) {
        JournalHandler h = handlers.get(e.kind());
        if (h == null) {
            if (warnedKinds.add(e.kind())) {
                log.warning("Diario: hay operaciones pendientes de tipo '" + e.kind() + "' sin handler registrado.");
            }
            return CompletableFuture.completedFuture(false);
        }
        return CompletableFuture.supplyAsync(() -> {
            try {
                return h.reconcile(e);
            } catch (Throwable ex) {
                log.log(Level.WARNING, "Diario: falló la reconciliación de " + e.id(), ex);
                return JournalHandler.Outcome.RETRY_LATER;
            }
        }, main).thenCompose(o -> switch (o) {
            case APPLY -> applied(e.id()).thenApply(v -> true);
            case REVERT -> reverted(e.id()).thenApply(v -> true);
            case RETRY_LATER -> CompletableFuture.completedFuture(false);
        });
    }
}
