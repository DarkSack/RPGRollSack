package com.sack.rpgroll.utilities.device;

import org.bukkit.block.Block;

/** Posición de un bloque en un mundo (por nombre, para poder usarla fuera del hilo principal). */
public record BlockPos(String world, int x, int y, int z) {
    public ChunkKey chunk() {
        return new ChunkKey(world, x >> 4, z >> 4);
    }

    public static BlockPos of(Block b) {
        return new BlockPos(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
    }
}
