package com.sack.rpgroll.cooking.contest;

import com.sack.rpgroll.common.storage.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Los concursos en SQLite o MySQL. */
public final class SqlContestStore implements ContestStore {

    private final Database db;

    /** @param db null si no se pudo abrir: entonces no carga */
    public SqlContestStore(Database db) {
        this.db = db;
    }

    @Override
    public CompletableFuture<Loaded> load() {
        return db == null ? CompletableFuture.failedFuture(new IllegalStateException("Sin base de datos")) : db.submit(c -> {
            Contest last = null;
            try (PreparedStatement s = c.prepareStatement("SELECT id, dish, starts, ends, closed FROM contest ORDER BY starts DESC LIMIT 1");
                 ResultSet rs = s.executeQuery()) {
                if (rs.next()) {
                    last = new Contest(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getLong(3), rs.getLong(4), rs.getInt(5) != 0,
                            entries(c, rs.getString(1)));
                }
            }
            List<Prize> prizes = new ArrayList<>();
            try (PreparedStatement s = c.prepareStatement("SELECT e.contest, e.player, t.dish, e.quality, e.place FROM contest_entry e"
                    + " JOIN contest t ON t.id = e.contest WHERE e.place > 0 AND e.rewarded = 0"); ResultSet rs = s.executeQuery()) {
                while (rs.next()) {
                    prizes.add(new Prize(UUID.fromString(rs.getString(1)), UUID.fromString(rs.getString(2)), rs.getString(3), rs.getInt(4), rs.getInt(5)));
                }
            }
            return new Loaded(last, prizes);
        });
    }

    private static List<Contest.Entry> entries(Connection c, String contest) throws SQLException {
        List<Contest.Entry> out = new ArrayList<>();
        try (PreparedStatement s = c.prepareStatement("SELECT player, name, quality, made FROM contest_entry WHERE contest = ?")) {
            s.setString(1, contest);
            try (ResultSet rs = s.executeQuery()) {
                while (rs.next()) {
                    out.add(new Contest.Entry(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getInt(3), rs.getLong(4)));
                }
            }
        }
        return out;
    }

    @Override
    public CompletableFuture<Void> start(Contest contest) {
        return db.submit(c -> {
            try (PreparedStatement s = c.prepareStatement("INSERT INTO contest(id, dish, starts, ends, closed) VALUES (?, ?, ?, ?, 0)")) {
                s.setString(1, contest.id().toString());
                s.setString(2, contest.dish());
                s.setLong(3, contest.starts());
                s.setLong(4, contest.ends());
                s.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<Void> enter(UUID contest, Contest.Entry entry) {
        return db.submit(c -> {
            try (PreparedStatement s = c.prepareStatement(
                    "REPLACE INTO contest_entry(contest, player, name, quality, made, place, rewarded) VALUES (?, ?, ?, ?, ?, 0, 0)")) {
                s.setString(1, contest.toString());
                s.setString(2, entry.player().toString());
                s.setString(3, entry.name());
                s.setInt(4, entry.quality());
                s.setLong(5, entry.made());
                s.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<Boolean> finish(Contest contest) {
        List<Contest.Entry> ranking = List.copyOf(contest.ranking());
        return db.submit(c -> {
            c.setAutoCommit(false);
            try {
                boolean closed;
                try (PreparedStatement s = c.prepareStatement("UPDATE contest SET closed = 1 WHERE id = ? AND closed = 0")) {
                    s.setString(1, contest.id().toString());
                    closed = s.executeUpdate() == 1;
                }
                try (PreparedStatement s = c.prepareStatement("UPDATE contest_entry SET place = ? WHERE contest = ? AND player = ?")) {
                    for (int i = 0; closed && i < ranking.size(); i++) {
                        s.setInt(1, i + 1);
                        s.setString(2, contest.id().toString());
                        s.setString(3, ranking.get(i).player().toString());
                        s.addBatch();
                    }
                    s.executeBatch();
                }
                c.commit();
                return closed;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(true);
            }
        });
    }

    @Override
    public CompletableFuture<Boolean> rewarded(UUID contest, UUID player) {
        return db.submit(c -> {
            try (PreparedStatement s = c.prepareStatement("UPDATE contest_entry SET rewarded = 1 WHERE contest = ? AND player = ? AND rewarded = 0")) {
                s.setString(1, contest.toString());
                s.setString(2, player.toString());
                return s.executeUpdate() == 1;
            }
        });
    }
}
