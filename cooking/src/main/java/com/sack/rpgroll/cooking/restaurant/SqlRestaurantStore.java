package com.sack.rpgroll.cooking.restaurant;

import com.sack.rpgroll.common.storage.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Los restaurantes en SQLite o MySQL. */
public final class SqlRestaurantStore implements RestaurantStore {

    private final Database db;

    /** @param db null si no se pudo abrir: entonces no carga */
    public SqlRestaurantStore(Database db) {
        this.db = db;
    }

    @Override
    public CompletableFuture<Loaded> load() {
        return db == null ? CompletableFuture.failedFuture(new IllegalStateException("Sin base de datos")) : db.submit(c -> {
            Map<String, Map<String, Double>> cards = new HashMap<>();
            try (PreparedStatement s = c.prepareStatement("SELECT restaurant, dish, price FROM restaurant_dish ORDER BY dish");
                 ResultSet rs = s.executeQuery()) {
                while (rs.next()) {
                    cards.computeIfAbsent(rs.getString(1), k -> new LinkedHashMap<>()).put(rs.getString(2), rs.getDouble(3));
                }
            }
            List<Restaurant> restaurants = new ArrayList<>();
            try (PreparedStatement s = c.prepareStatement("SELECT id, owner, name, world, x, y, z, serving FROM restaurant"); ResultSet rs = s.executeQuery()) {
                while (rs.next()) {
                    restaurants.add(new Restaurant(UUID.fromString(rs.getString(1)), UUID.fromString(rs.getString(2)), rs.getString(3),
                            new Restaurant.Place(UUID.fromString(rs.getString(4)), rs.getInt(5), rs.getInt(6), rs.getInt(7)), rs.getInt(8) != 0,
                            cards.getOrDefault(rs.getString(1), Map.of())));
                }
            }
            List<Order> orders = new ArrayList<>();
            try (PreparedStatement s = c.prepareStatement("SELECT id, restaurant, customer, dish, price, made FROM restaurant_order ORDER BY made");
                 ResultSet rs = s.executeQuery()) {
                while (rs.next()) {
                    orders.add(new Order(UUID.fromString(rs.getString(1)), UUID.fromString(rs.getString(2)), UUID.fromString(rs.getString(3)),
                            rs.getString(4), rs.getDouble(5), rs.getLong(6)));
                }
            }
            return new Loaded(restaurants, orders);
        });
    }

    @Override
    public CompletableFuture<Void> save(Restaurant r) {
        return db.submit(c -> {
            c.setAutoCommit(false);
            try {
                write(c, r);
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

    private static void write(Connection c, Restaurant r) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("REPLACE INTO restaurant(id, owner, name, world, x, y, z, serving) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
            s.setString(1, r.id().toString());
            s.setString(2, r.owner().toString());
            s.setString(3, r.name());
            s.setString(4, r.place().world().toString());
            s.setInt(5, r.place().x());
            s.setInt(6, r.place().y());
            s.setInt(7, r.place().z());
            s.setInt(8, r.serving() ? 1 : 0);
            s.executeUpdate();
        }
        dropCard(c, r.id());
        try (PreparedStatement s = c.prepareStatement("INSERT INTO restaurant_dish(restaurant, dish, price) VALUES (?, ?, ?)")) {
            for (Map.Entry<String, Double> dish : r.card().entrySet()) {
                s.setString(1, r.id().toString());
                s.setString(2, dish.getKey());
                s.setDouble(3, dish.getValue());
                s.addBatch();
            }
            s.executeBatch();
        }
    }

    private static void dropCard(Connection c, UUID restaurant) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("DELETE FROM restaurant_dish WHERE restaurant = ?")) {
            s.setString(1, restaurant.toString());
            s.executeUpdate();
        }
    }

    @Override
    public CompletableFuture<Void> delete(UUID restaurant) {
        return db.submit(c -> {
            dropCard(c, restaurant);
            try (PreparedStatement s = c.prepareStatement("DELETE FROM restaurant WHERE id = ?")) {
                s.setString(1, restaurant.toString());
                s.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<Void> add(Order order) {
        return db.submit(c -> {
            try (PreparedStatement s = c.prepareStatement(
                    "INSERT INTO restaurant_order(id, restaurant, customer, dish, price, made) VALUES (?, ?, ?, ?, ?, ?)")) {
                s.setString(1, order.id().toString());
                s.setString(2, order.restaurant().toString());
                s.setString(3, order.customer().toString());
                s.setString(4, order.dish());
                s.setDouble(5, order.price());
                s.setLong(6, order.made());
                s.executeUpdate();
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<Boolean> close(UUID order) {
        return db.submit(c -> {
            try (PreparedStatement s = c.prepareStatement("DELETE FROM restaurant_order WHERE id = ?")) {
                s.setString(1, order.toString());
                return s.executeUpdate() == 1;
            }
        });
    }
}
