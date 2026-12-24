package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.device.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaterBodyTest {
    private static BlockPos at(int x, int y, int z) { return new BlockPos("w", x, y, z); }

    private static Set<BlockPos> pond(int side, int deep) {
        Set<BlockPos> out = new HashSet<>();
        for (int x = 0; x < side; x++) for (int z = 0; z < side; z++) for (int y = 0; y < deep; y++) out.add(at(x, -y, z));
        return out;
    }

    @Test void countsWhatTouches() {
        Set<BlockPos> water = pond(3, 1);
        water.add(at(3, 0, 3)); // en diagonal no toca
        assertEquals(9, WaterBody.count(at(0, 0, 0), 100, water::contains));
        assertEquals(0, WaterBody.count(at(9, 0, 9), 100, water::contains));
    }

    @Test void stopsAsSoonAsThereIsEnough() {
        int[] reads = {0};
        Set<BlockPos> water = pond(6, 6);
        assertEquals(12, WaterBody.count(at(0, 0, 0), 12, p -> {
            reads[0]++;
            return water.contains(p);
        }));
        assertTrue(reads[0] < 80, reads[0] + " lecturas");
    }

    @Test void looksFiveBlocksAway() {
        Set<BlockPos> canal = new HashSet<>();
        for (int x = 0; x < 20; x++) canal.add(at(x, 0, 0));
        assertEquals(6, WaterBody.count(at(0, 0, 0), 100, canal::contains));
    }
}
