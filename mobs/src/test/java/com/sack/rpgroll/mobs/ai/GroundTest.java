package com.sack.rpgroll.mobs.ai;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Escenario 20: no va a donde se haga daño ni a donde no quepa. Suelo de piedra hasta y=63. */
class GroundTest {

    private final Map<Integer, Material> column = new HashMap<>();
    private final World world = mock(World.class);

    private Double y(boolean swims) {
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(true);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenAnswer(call -> block(call.getArgument(1)));
        Location spot = Ground.spot(world, new Vec(0.5, 64, 0.5), swims);
        return spot == null ? null : spot.getY();
    }

    private Block block(int y) {
        Material type = column.getOrDefault(y, y < 64 ? Material.STONE : Material.AIR);
        Block block = mock(Block.class);
        when(block.getType()).thenReturn(type);
        when(block.isPassable()).thenReturn(type != Material.STONE && type != Material.MAGMA_BLOCK);
        when(block.isLiquid()).thenReturn(type == Material.WATER || type == Material.LAVA);
        when(block.getRelative(anyInt(), anyInt(), anyInt())).thenAnswer(call -> block(y + call.<Integer>getArgument(1)));
        return block;
    }

    @Test
    void flatGround() {
        assertEquals(64, y(false));
    }

    @Test
    void aStepUp() {
        column.put(64, Material.STONE);
        assertEquals(65, y(false));
    }

    @Test
    void wallHoleAndHarm() {
        for (int up = 64; up < 72; up++) {
            column.put(up, Material.STONE);
        }
        for (int down = 55; down < 64; down++) {
            column.put(down, Material.STONE);
        }
        assertNull(y(false), "pared");
        column.clear();
        for (int down = 50; down < 64; down++) {
            column.put(down, Material.AIR);
        }
        assertNull(y(false), "vacío");
        column.clear();
        column.put(63, Material.MAGMA_BLOCK);
        assertNull(y(false), "magma");
        column.put(63, Material.LAVA);
        assertNull(y(false), "lava");
    }

    @Test
    void waterOnlyIfItIsAlreadyInIt() {
        column.put(63, Material.WATER);
        column.put(62, Material.WATER);
        column.put(61, Material.WATER);
        column.put(60, Material.WATER);
        assertNull(y(false));
        assertEquals(63, y(true));
    }

    @Test
    void unloadedChunk() {
        assertNull(Ground.spot(world, new Vec(0, 64, 0), false));
    }

}
