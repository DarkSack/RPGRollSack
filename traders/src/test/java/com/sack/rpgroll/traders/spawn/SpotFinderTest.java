package com.sack.rpgroll.traders.spawn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traders.fakes.Spawns;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Random;
import java.util.Set;

class SpotFinderTest {

    /** Suelo llano a y 63, con una galería de 3 de alto cuyo suelo está en {@code cave - 1}. */
    static class Flat implements Terrain {
        int cave = 10;
        int top = 63;
        int height = 3;
        boolean loaded = true;
        boolean roofed;
        int light = 15;
        boolean structure;

        public boolean loaded(int x, int z) {
            return loaded;
        }

        public int minY() {
            return -64;
        }

        public int maxY() {
            return 319;
        }

        public int highestY(int x, int z) {
            return top;
        }

        public boolean roofed() {
            return roofed;
        }

        public boolean floor(int x, int y, int z) {
            return y <= top && !free(x, y, z);
        }

        public boolean free(int x, int y, int z) {
            return y > top || y >= cave && y < cave + height;
        }

        public int light(int x, int y, int z) {
            return light;
        }

        public int skyLight(int x, int y, int z) {
            return y > top ? 15 : 0;
        }

        public boolean inStructure(int x, int y, int z, Set<String> ids) {
            return structure && ids.contains("minecraft:village_plains");
        }
    }

    final Flat world = new Flat();

    Optional<Spot> find(String spawn, int playerY) {
        return SpotFinder.find(world, Spawns.trader("a", spawn).spawn(), Spawns.settings(""), 0, playerY, 0,
                new Random(3));
    }

    @Test
    void surfaceStandsOnTopInsideTheRing() {
        for (int i = 0; i < 200; i++) {
            Spot s = SpotFinder.find(world, Spawns.trader("a", "type: WANDERING").spawn(), Spawns.settings(""), 0, 64,
                    0, new Random(i)).orElseThrow();
            assertEquals(64, s.y());
            double d = Math.hypot(s.x(), s.z());
            assertTrue(d >= 15 && d <= 49, "distancia " + d);
        }
    }

    @Test
    void neverOnTheNetherRoof() {
        world.roofed = true;
        world.top = 127;
        world.cave = 40;
        assertEquals(40, find("type: DIMENSION, environments: [NETHER]", 45).orElseThrow().y());
    }

    @Test
    void neverInAnUnloadedColumn() {
        world.loaded = false;
        assertTrue(find("type: WANDERING", 64).isEmpty());
    }

    @Test
    void undergroundNeedsACaveInRange() {
        assertEquals(10, find("type: UNDERGROUND, y-min: -40, y-max: 30", 12).orElseThrow().y());
        assertTrue(find("type: UNDERGROUND, y-min: -40, y-max: 5", 12).isEmpty());
        world.cave = 59; // un sótano: hay techo, pero no es una cueva
        assertTrue(find("type: UNDERGROUND", 60).isEmpty());
    }

    @Test
    void caveTooFarFromThePlayerIsNotScanned() {
        assertTrue(find("type: UNDERGROUND", 64).isEmpty());
    }

    @Test
    void needsTwoFreeBlocks() {
        world.height = 1;
        assertTrue(find("type: UNDERGROUND", 12).isEmpty());
    }

    @Test
    void lightAndHeightAreChecked() {
        assertTrue(find("type: WANDERING, max-light: 7", 64).isEmpty());
        assertTrue(find("type: WANDERING, y-max: 60", 64).isEmpty());
        world.light = 7;
        assertTrue(find("type: WANDERING, max-light: 7", 64).isPresent());
    }

    @Test
    void structureMustContainTheSpot() {
        assertTrue(find("type: STRUCTURE, structures: [village_plains]", 64).isEmpty());
        world.structure = true;
        assertEquals(64, find("type: STRUCTURE, structures: [village_plains]", 64).orElseThrow().y());
    }
}
