package com.sack.rpgroll.cooking.chef;

import com.sack.rpgroll.common.storage.Database;
import com.sack.rpgroll.common.storage.Schema;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Los cocineros en SQLite o MySQL. */
public final class SqlChefStore implements ChefStore {

    /** Un paso por versión. Uno que ya salió no se edita: se añade otro. */
    public static final List<Schema.Step> SCHEMA = List.of(d -> List.of(
            "CREATE TABLE IF NOT EXISTS chef(player " + d.shortText() + " PRIMARY KEY, xp BIGINT NOT NULL, recent TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS chef_dish(player " + d.shortText() + " NOT NULL, dish " + d.shortText() + " NOT NULL,"
                    + " cooked INTEGER NOT NULL, best INTEGER NOT NULL, PRIMARY KEY(player, dish))"));

    private final Database db;

    public SqlChefStore(Database db) {
        this.db = db;
    }

    @Override
    public CompletableFuture<Chef> load(UUID player) {
        return db.submit(c -> {
            Chef chef = new Chef();
            try (PreparedStatement s = c.prepareStatement("SELECT xp, recent FROM chef WHERE player = ?")) {
                s.setString(1, player.toString());
                try (ResultSet rs = s.executeQuery()) {
                    if (rs.next()) {
                        chef.xp = rs.getLong(1);
                        if (!rs.getString(2).isEmpty()) {
                            chef.recent.addAll(List.of(rs.getString(2).split(",")));
                        }
                    }
                }
            }
            try (PreparedStatement s = c.prepareStatement("SELECT dish, cooked, best FROM chef_dish WHERE player = ?")) {
                s.setString(1, player.toString());
                try (ResultSet rs = s.executeQuery()) {
                    while (rs.next()) {
                        chef.dishes.put(rs.getString(1), new Chef.Dish(rs.getInt(2), rs.getInt(3)));
                    }
                }
            }
            return chef;
        });
    }

    /** Todo o nada. REPLACE vale igual en SQLite y en MySQL. */
    @Override
    public CompletableFuture<Void> save(UUID player, Chef chef) {
        return db.submit(c -> {
            c.setAutoCommit(false);
            try {
                write(c, player.toString(), chef);
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(true);
            }
            return null;
        });
    }

    private static void write(Connection c, String player, Chef chef) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("REPLACE INTO chef(player, xp, recent) VALUES (?, ?, ?)")) {
            s.setString(1, player);
            s.setLong(2, chef.xp);
            s.setString(3, String.join(",", chef.recent));
            s.executeUpdate();
        }
        try (PreparedStatement s = c.prepareStatement("REPLACE INTO chef_dish(player, dish, cooked, best) VALUES (?, ?, ?, ?)")) {
            for (Map.Entry<String, Chef.Dish> dish : chef.dishes.entrySet()) {
                s.setString(1, player);
                s.setString(2, dish.getKey());
                s.setInt(3, dish.getValue().cooked());
                s.setInt(4, dish.getValue().best());
                s.addBatch();
            }
            s.executeBatch();
        }
    }
}
