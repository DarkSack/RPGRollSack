package com.sack.rpgroll.cooking.nutrition;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileCodecTest {

    private static Profile full() {
        Profile p = new Profile(30);
        for (int i = 0; i < 70; i++) {
            p.eat("plato_de_nombre_largo_" + i, Nutrients.ZERO.with(Nutrient.FRUIT, 0.3));
        }
        p.food = new Profile.Active("spicy", 340);
        p.health = 21.5;
        return p;
    }

    @Test
    void roundTrip() {
        Profile p = full();
        Profile read = ProfileCodec.read(ProfileCodec.write(p));
        assertFalse(read.locked);
        assertEquals(p.bars, read.bars);
        assertEquals(p.recent, read.recent);
        assertEquals(p.tried, read.tried);
        assertEquals(p.food, read.food);
        assertEquals(null, read.drink);
        assertEquals(21.5, read.health);
        assertTrue(ProfileCodec.write(p).length < 4096);
    }

    @Test
    void garbageLocks() {
        byte[] good = ProfileCodec.write(full());
        assertTrue(ProfileCodec.read(Arrays.copyOf(good, good.length / 2)).locked);
        assertTrue(ProfileCodec.read(new byte[0]).locked);
        assertTrue(ProfileCodec.read(Arrays.copyOf(good, good.length + 1)).locked);
        byte[] newer = good.clone();
        newer[0] = 9;
        assertTrue(ProfileCodec.read(newer).locked);
    }
}
