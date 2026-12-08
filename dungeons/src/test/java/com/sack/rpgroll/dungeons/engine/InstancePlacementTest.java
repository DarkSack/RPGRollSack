package com.sack.rpgroll.dungeons.engine;

import com.sack.rpgroll.dungeons.core.DungeonBounds;
import com.sack.rpgroll.dungeons.core.DungeonPoint;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InstancePlacementTest {

    private final World plotWorld = mock(World.class);
    private final DungeonBounds bounds = new DungeonBounds("world", -60, 20, -100, 60, 80, 60);
    private final InstancePlacement placement;

    InstancePlacementTest() {
        when(plotWorld.getName()).thenReturn("rpgroll_instances");
        placement = InstancePlacement.of(plotWorld, bounds, 2048, 0);
    }

    @Test
    void atTranslatesFromBoundsMinToOrigin() {
        Location at = placement.at(new DungeonPoint("world", 0, 50, 0, 90, 10));

        assertSame(plotWorld, at.getWorld());
        assertEquals(2108, at.getX());
        assertEquals(50, at.getY());
        assertEquals(100, at.getZ());
        assertEquals(90, at.getYaw());
        assertEquals(10, at.getPitch());
    }

    @Test
    void toYamlInvertsAt() {
        assertArrayEquals(new int[] { 0, 50, 0 }, placement.toYaml(2108, 50, 100));
    }

    @Test
    void boxIsTheBoundsMovedToThePlot() {
        DungeonBounds box = placement.box(bounds);

        assertEquals("rpgroll_instances", box.world());
        assertTrue(box.containsBlock(new DungeonPoint("rpgroll_instances", 2048, 20, 0, 0, 0)));
        assertTrue(box.containsBlock(new DungeonPoint("rpgroll_instances", 2168, 80, 160, 0, 0)));
        assertFalse(box.containsBlock(new DungeonPoint("world", 2048, 20, 0, 0, 0)));
    }
}
