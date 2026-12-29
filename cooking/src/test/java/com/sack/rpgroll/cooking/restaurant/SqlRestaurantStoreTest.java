package com.sack.rpgroll.cooking.restaurant;

import com.sack.rpgroll.common.storage.Database;
import com.sack.rpgroll.cooking.CookingSchema;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqlRestaurantStoreTest {

    @TempDir Path dir;

    private Database open(int steps) throws Exception {
        return Database.open("Prueba", dir, null, getClass().getClassLoader(), CookingSchema.STEPS.subList(0, steps), Logger.getAnonymousLogger());
    }

    @Test
    void remembersEverythingAfterRestarting() throws Exception {
        open(1).close(); // la base de la 0.6.0
        UUID id = new UUID(1, 1);
        Restaurant restaurant = new Restaurant(id, new UUID(0, 7), "Casa de Ana ñ", new Restaurant.Place(new UUID(8, 8), -5, 64, 9), true,
                Map.of("loaf", 12.5, "ramen", 0.0));
        Order order = new Order(new UUID(2, 2), id, new UUID(0, 9), "loaf", 12.5, 1_700_000_000_123L);
        try (Database db = open(2)) {
            SqlRestaurantStore store = new SqlRestaurantStore(db);
            store.save(restaurant).join();
            restaurant.price("ramen", null);
            restaurant.serving = false;
            store.save(restaurant).join();
            store.add(order).join();
        }
        try (Database db = open(2)) {
            SqlRestaurantStore store = new SqlRestaurantStore(db);
            RestaurantStore.Loaded back = store.load().join();
            Restaurant one = back.restaurants().getFirst();
            assertEquals("Casa de Ana ñ", one.name());
            assertEquals(restaurant.place(), one.place());
            assertEquals(Map.of("loaf", 12.5), one.card());
            assertFalse(one.serving());
            assertEquals(List.of(order), back.orders());
            store.delete(id).join();
            assertEquals(List.of(order), store.load().join().orders()); // lo pagado sigue hasta que se devuelva
            assertTrue(store.close(order.id()).join());
            assertFalse(store.close(order.id()).join());
            assertEquals(new RestaurantStore.Loaded(List.of(), List.of()), store.load().join());
        }
    }

    @Test
    void withoutDatabaseItDoesNotLoad() {
        assertTrue(new SqlRestaurantStore(null).load().isCompletedExceptionally());
    }
}
