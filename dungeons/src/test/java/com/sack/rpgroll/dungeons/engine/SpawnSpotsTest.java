package com.sack.rpgroll.dungeons.engine;

import com.sack.rpgroll.dungeons.core.DungeonBounds;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.function.IntPredicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SpawnSpotsTest {

    private final World world = mock(World.class);
    private final Location entry = new Location(world, 0.5, 64, 0.5);

    SpawnSpotsTest() {
        when(world.getName()).thenReturn("world");
        passableWhen(y -> y >= 64);
    }

    private void passableWhen(IntPredicate y) {
        Block air = mock(Block.class);
        when(air.isPassable()).thenReturn(true);
        Block stone = mock(Block.class);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt()))
                .thenAnswer(i -> y.test(i.getArgument(1)) ? air : stone);
    }

    private void wallAt(double distance) {
        when(world.rayTraceBlocks(any(Location.class), any(Vector.class), anyDouble(), any(), anyBoolean()))
                .thenAnswer(i -> new RayTraceResult(i.<Location>getArgument(0).toVector()
                        .add(i.<Vector>getArgument(1).clone().normalize().multiply(distance))));
    }

    private double flatDistance(Location spot) {
        return Math.hypot(spot.getX() - entry.getX(), spot.getZ() - entry.getZ());
    }

    @Test
    void mobsDoNotAppearOnTopOfThePlayers() {
        Random random = new Random(7);
        for (int i = 0; i < 200; i++) {
            Location spot = SpawnSpots.near(entry, DungeonBounds.none(), random);
            assertTrue(flatDistance(spot) >= 2, spot::toString);
            assertEquals(64, spot.getY());
        }
    }

    @Test
    void mobsNeverAppearBehindAWall() {
        wallAt(6);
        Random random = new Random(7);
        double farthest = 0;
        for (int i = 0; i < 200; i++) {
            farthest = Math.max(farthest, flatDistance(SpawnSpots.near(entry, DungeonBounds.none(), random)));
        }
        assertTrue(farthest > 2 && farthest < 6, "a " + farthest + " bloques");
    }

    @Test
    void aCrampedRoomFallsBackToTheEntry() {
        wallAt(2);
        assertEquals(entry, SpawnSpots.near(entry, DungeonBounds.none(), new Random(7)));
    }

    @Test
    void mobsDoNotAppearOutsideTheBounds() {
        DungeonBounds tight = new DungeonBounds("world", -1, 60, -1, 1, 70, 1);
        assertEquals(entry, SpawnSpots.near(entry, tight, new Random(7)));
    }

    @Test
    void mobsDoNotAppearOverAPit() {
        passableWhen(y -> true);
        assertEquals(entry, SpawnSpots.near(entry, DungeonBounds.none(), new Random(7)));
    }

    @Test
    void inBoxFindsStandingSpotInsideBox() {
        BoundingBox box = new BoundingBox(10, 60, 10, 20, 70, 20);
        Random random = new Random(7);
        for (int i = 0; i < 50; i++) {
            Location spot = SpawnSpots.inBox(world, box, random);
            assertEquals(64, spot.getY());
            assertTrue(box.contains(spot.toVector()), spot::toString);
        }
    }

    @Test
    void inBoxReturnsNullWhenAllSolid() {
        passableWhen(y -> false);
        assertNull(SpawnSpots.inBox(world, new BoundingBox(10, 60, 10, 20, 70, 20), new Random(7)));
    }
}
