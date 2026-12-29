package com.sack.rpgroll.cooking.crop;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CropCodecTest {

    private static Field full() {
        Field field = new Field();
        for (int i = 0; i < 256; i++) {
            Plant plant = new Plant(i % 3 == 0 ? "tomato" : "onion", 123_456_789_000L + i);
            plant.stage = i % Crop.STAGES;
            plant.progress = i * 7.25;
            plant.boosted = i % 2 == 0;
            plant.rich = i % 5 == 0;
            plant.fine = i % 6 == 0;
            plant.fruit = i % 7 == 0;
            plant.sheltered = i % 3 == 0;
            Cell cell = new Cell(i & 15, i % 2 == 0 ? -60 : 310, i >> 4);
            field.plants.put(cell, plant);
            field.soils.put(cell, new Soil(i % 101, i % 4 == 0 ? null : "corn"));
        }
        return field;
    }

    @Test
    void roundTrip() {
        Field field = full();
        Field read = CropCodec.read(CropCodec.write(field));
        assertFalse(read.locked);
        assertEquals(field.soils, read.soils);
        assertEquals(field.plants.keySet(), read.plants.keySet());
        field.plants.forEach((cell, plant) -> assertEquals(plant.toString(), read.plants.get(cell).toString()));
    }

    @Test
    void size() {
        int bytes = CropCodec.write(full()).length;
        assertTrue(bytes < 8192, bytes + " bytes");
    }

    @Test
    void garbageLocks() {
        byte[] good = CropCodec.write(full());
        assertTrue(CropCodec.read(Arrays.copyOf(good, good.length / 2)).locked);
        assertTrue(CropCodec.read(new byte[0]).locked);
        byte[] newer = good.clone();
        newer[0] = 9;
        assertTrue(CropCodec.read(newer).locked);
        byte[] badIndex = good.clone();
        badIndex[1] = 0; // sin tabla de nombres
        assertTrue(CropCodec.read(badIndex).locked);
    }
}
