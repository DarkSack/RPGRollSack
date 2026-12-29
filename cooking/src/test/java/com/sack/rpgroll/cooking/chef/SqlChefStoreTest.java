package com.sack.rpgroll.cooking.chef;

import com.sack.rpgroll.common.storage.Database;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SqlChefStoreTest {

    @TempDir Path dir;

    private Database open() throws Exception {
        return Database.open("Prueba", dir, null, getClass().getClassLoader(), com.sack.rpgroll.cooking.CookingSchema.STEPS, Logger.getAnonymousLogger());
    }

    @Test
    void keepsEachPlayerApart() throws Exception {
        UUID ana = new UUID(0, 1);
        UUID leo = new UUID(0, 2);
        Chef chef = new Chef();
        chef.cooked("loaf", 2, 40, 20);
        chef.cooked("salt", 0, 3, 20);
        chef.cooked("loaf", 1, 30, 20);
        chef.specialty = com.sack.rpgroll.cooking.model.Specialty.FIELD;
        chef.learned.add("ramen");
        try (Database db = open()) {
            SqlChefStore store = new SqlChefStore(db);
            store.save(ana, chef).join();
            Chef other = new Chef();
            other.cooked("loaf", 0, 5, 20);
            store.save(leo, other).join();
            chef.cooked("salt", 1, 1, 20);
            store.save(ana, chef).join();
        }
        try (Database db = open()) {
            Chef back = new SqlChefStore(db).load(ana).join();
            assertEquals(74, back.xp);
            assertEquals(com.sack.rpgroll.cooking.model.Specialty.FIELD, back.specialty);
            assertEquals(java.util.Set.of("ramen"), back.learned);
            assertEquals(List.of("loaf", "salt", "loaf", "salt"), back.recent);
            assertEquals(Map.of("loaf", new Chef.Dish(2, 2), "salt", new Chef.Dish(2, 1)), back.dishes);
            assertEquals(5, new SqlChefStore(db).load(leo).join().xp);
        }
    }

    @Test
    void someoneNewStartsFromZero() throws Exception {
        try (Database db = open()) {
            Chef chef = new SqlChefStore(db).load(new UUID(0, 9)).join();
            assertEquals(0, chef.xp);
            assertEquals(List.of(), chef.recent);
            assertEquals(Map.of(), chef.dishes);
        }
    }
}
