package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.storage.Database;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Confianza por dueño (u_trust). Toda la tabla vive en una caché que se carga al habilitar y no se desaloja nunca:
 * la máquina de un dueño desconectado sigue abierta a su gente de confianza. {@link #isTrusted} no toca la base.
 * La caché solo la toca el hilo principal ({@code main}).
 */
public final class TrustRepository {
    private final Database db;
    private final Executor main;
    private final Map<UUID, Set<UUID>> cache = new HashMap<>();
    private boolean loaded;
    private long version;

    /**
     * Hilo principal: sube con cada cambio de la caché (la carga, dar y quitar confianza). La red de energía la mira
     * para rehacer las aristas entre dueños distintos, que se calculan con la confianza.
     */
    public long version() {
        return version;
    }

    public TrustRepository(Database db, Executor main) {
        this.db = db;
        this.main = main;
    }

    /** Hilo principal, solo lee la caché. Hasta que termina {@link #loadAll}, false: es el lado seguro. */
    public boolean isTrusted(UUID owner, UUID other) {
        Set<UUID> s = cache.get(owner);
        return loaded && s != null && s.contains(other);
    }

    /**
     * Una vez, al habilitar: lee u_trust entera en el hilo de la base y la vuelca en la caché en el principal. Una
     * escritura pedida antes llega a la base después de esta lectura y se aplica a la caché después de ella.
     */
    public CompletableFuture<Void> loadAll() {
        return db.submit(c -> {
            Map<UUID, Set<UUID>> all = new HashMap<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT owner, trusted FROM u_trust");
                    ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    all.computeIfAbsent(UUID.fromString(rs.getString(1)), k -> new HashSet<>())
                            .add(UUID.fromString(rs.getString(2)));
                }
            }
            return all;
        }).thenAcceptAsync(all -> {
            all.forEach((owner, set) -> cache.computeIfAbsent(owner, k -> new HashSet<>()).addAll(set));
            loaded = true;
            version++;
        }, main);
    }

    /** La caché cambia en el hilo principal cuando la base confirma, y el futuro se completa después. */
    public CompletableFuture<Void> trust(UUID owner, UUID other) {
        return db.submit(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    db.dialect().insertIgnore() + " INTO u_trust(owner, trusted) VALUES(?,?)")) {
                ps.setString(1, owner.toString());
                ps.setString(2, other.toString());
                ps.executeUpdate();
            }
            return null;
        }).thenRunAsync(() -> {
            cache.computeIfAbsent(owner, k -> new HashSet<>()).add(other);
            version++;
        }, main);
    }

    /** Como {@link #trust}: la caché cambia cuando la base confirma. */
    public CompletableFuture<Void> untrust(UUID owner, UUID other) {
        return db.submit(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM u_trust WHERE owner = ? AND trusted = ?")) {
                ps.setString(1, owner.toString());
                ps.setString(2, other.toString());
                ps.executeUpdate();
            }
            return null;
        }).thenRunAsync(() -> {
            Set<UUID> s = cache.get(owner);
            if (s != null) {
                s.remove(other);
            }
            version++;
        }, main);
    }

    public CompletableFuture<Set<UUID>> trusted(UUID owner) {
        return db.submit(c -> {
            Set<UUID> out = new HashSet<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT trusted FROM u_trust WHERE owner = ?")) {
                ps.setString(1, owner.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        out.add(UUID.fromString(rs.getString(1)));
                    }
                }
            }
            return out;
        });
    }
}
