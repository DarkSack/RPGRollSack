package com.sack.rpgroll.utilities.audit;

import com.sack.rpgroll.utilities.storage.Database;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Registro de eventos de administración y anomalías. */
public final class AuditLog {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());
    private final Database db;
    private final Logger log = Logger.getLogger("RPGRoll-Utilities");

    public AuditLog(Database db) {
        this.db = db;
    }

    /** Sin esperar: si falla, solo se avisa en el log. */
    public void record(String actor, String action, String target, String detail) {
        db.submit(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO u_audit(actor, action, target, detail, created_at) VALUES(?,?,?,?,?)")) {
                ps.setString(1, actor);
                ps.setString(2, action);
                ps.setString(3, target);
                ps.setString(4, detail);
                ps.setLong(5, System.currentTimeMillis());
                ps.executeUpdate();
            }
            return null;
        }).exceptionally(ex -> {
            log.log(Level.WARNING, "No se pudo anotar la auditoría: " + action, ex);
            return null;
        });
    }

    /** Las últimas {@code n} líneas, la más nueva primero. */
    public CompletableFuture<List<String>> last(int n) {
        return db.submit(c -> {
            List<String> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT actor, action, target, detail, created_at FROM u_audit ORDER BY id DESC LIMIT ?")) {
                ps.setInt(1, n);
                try (ResultSet r = ps.executeQuery()) {
                    while (r.next()) {
                        out.add(FMT.format(Instant.ofEpochMilli(r.getLong(5))) + " " + r.getString(1) + " "
                                + r.getString(2) + " " + r.getString(3) + " " + r.getString(4));
                    }
                }
            }
            return out;
        });
    }
}
