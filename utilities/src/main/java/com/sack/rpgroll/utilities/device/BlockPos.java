package com.sack.rpgroll.utilities.device;

import org.bukkit.block.Block;

import java.util.List;

/** Posición de un bloque en un mundo (por nombre, para poder usarla fuera del hilo principal). */
public record BlockPos(String world, int x, int y, int z) {
    public ChunkKey chunk() {
        return new ChunkKey(world, x >> 4, z >> 4);
    }

    /** N, S, E, W, UP, DOWN. */
    public List<BlockPos> neighbours() {
        return List.of(new BlockPos(world, x, y, z - 1), new BlockPos(world, x, y, z + 1),
                new BlockPos(world, x + 1, y, z), new BlockPos(world, x - 1, y, z),
                new BlockPos(world, x, y + 1, z), new BlockPos(world, x, y - 1, z));
    }

    public static BlockPos of(Block b) {
        return new BlockPos(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
    }
}
