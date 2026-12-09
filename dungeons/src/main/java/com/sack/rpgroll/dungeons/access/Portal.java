package com.sack.rpgroll.dungeons.access;

import org.bukkit.Location;

/** Región de bloques (esquinas incluidas) que abre el menú de entrada de una mazmorra al pisarla. */
public record Portal(String id, String dungeonId, String world, int minX, int minY, int minZ, int maxX, int maxY,
        int maxZ) {

    public Portal {
        int x0 = Math.min(minX, maxX), y0 = Math.min(minY, maxY), z0 = Math.min(minZ, maxZ);
        maxX = Math.max(minX, maxX);
        maxY = Math.max(minY, maxY);
        maxZ = Math.max(minZ, maxZ);
        minX = x0;
        minY = y0;
        minZ = z0;
    }

    public boolean contains(Location location) {
        if (location.getWorld() == null || !world.equals(location.getWorld().getName())) {
            return false;
        }
        int x = location.getBlockX(), y = location.getBlockY(), z = location.getBlockZ();
        return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
    }
}
