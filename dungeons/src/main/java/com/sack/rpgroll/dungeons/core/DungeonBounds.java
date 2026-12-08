package com.sack.rpgroll.dungeons.core;

import org.bukkit.Location;

/**
 * Cuboide simple (sin WorldGuard) que delimita el área física de una
 * dungeon — se usa para saber si un jugador sigue adentro (abandono por
 * salir caminando) y como referencia de "está libre/ocupada" ya que, por
 * decisión de alcance, una dungeon física solo tiene una corrida activa
 * a la vez (sin clonado de estructura).
 */
public record DungeonBounds(String world, double minX, double minY, double minZ,
        double maxX, double maxY, double maxZ) {

    public DungeonBounds {
        if (minX > maxX) {
            double tmp = minX;
            minX = maxX;
            maxX = tmp;
        }
        if (minY > maxY) {
            double tmp = minY;
            minY = maxY;
            maxY = tmp;
        }
        if (minZ > maxZ) {
            double tmp = minZ;
            minZ = maxZ;
            maxZ = tmp;
        }
    }

    public static DungeonBounds none() {
        return new DungeonBounds("world", 0, 0, 0, 0, 0, 0);
    }

    public boolean contains(Location location) {

        if (location.getWorld() == null || !location.getWorld().getName().equals(world)) {
            return false;
        }

        return location.getX() >= minX && location.getX() <= maxX
                && location.getY() >= minY && location.getY() <= maxY
                && location.getZ() >= minZ && location.getZ() <= maxZ;
    }

    /** Sin volumen: nadie configuró los límites. */
    public boolean isEmpty() {
        return minX == maxX || minY == maxY || minZ == maxZ;
    }

    /** Como {@link #contains}, pero por bloque: los bloques del borde máximo están dentro enteros. */
    public boolean containsBlock(DungeonPoint point) {
        return world.equals(point.world()) && within(point.x(), minX, maxX) && within(point.y(), minY, maxY)
                && within(point.z(), minZ, maxZ);
    }

    private static boolean within(double value, double min, double max) {
        return Math.floor(value) >= Math.floor(min) && Math.floor(value) <= max;
    }

    /** Bloques enteros que abarca en x, y, z: los del borde máximo cuentan. */
    public int[] blockSize() {
        return new int[] { (int) (Math.floor(maxX) - Math.floor(minX)) + 1,
                (int) (Math.floor(maxY) - Math.floor(minY)) + 1, (int) (Math.floor(maxZ) - Math.floor(minZ)) + 1 };
    }

    public DungeonPoint center() {
        return new DungeonPoint(world, (minX + maxX) / 2, (minY + maxY) / 2, (minZ + maxZ) / 2, 0, 0);
    }

}
