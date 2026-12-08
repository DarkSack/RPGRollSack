package com.sack.rpgroll.dungeons.engine;

import com.sack.rpgroll.dungeons.core.DungeonBounds;
import com.sack.rpgroll.dungeons.core.DungeonPoint;

import org.bukkit.Location;
import org.bukkit.World;

/**
 * Dónde cae una corrida instanciada: los puntos del YAML están escritos en la construcción original y se mueven a la
 * parcela. La esquina mínima de {@code bounds} va al origen de la parcela; la altura no cambia.
 */
public record InstancePlacement(World world, int dx, int dy, int dz) {

    public static InstancePlacement of(World world, DungeonBounds bounds, int originX, int originZ) {
        return new InstancePlacement(world, originX - (int) Math.floor(bounds.minX()), 0,
                originZ - (int) Math.floor(bounds.minZ()));
    }

    public Location at(DungeonPoint point) {
        return new Location(world, point.x() + dx, point.y() + dy, point.z() + dz, point.yaw(), point.pitch());
    }

    /** Un bloque de la parcela, en las coordenadas que usa el YAML. */
    public int[] toYaml(int x, int y, int z) {
        return new int[] { x - dx, y - dy, z - dz };
    }

    /** Los límites de la mazmorra, ya en la parcela. */
    public DungeonBounds box(DungeonBounds bounds) {
        return new DungeonBounds(world.getName(), bounds.minX() + dx, bounds.minY() + dy, bounds.minZ() + dz,
                bounds.maxX() + dx, bounds.maxY() + dy, bounds.maxZ() + dz);
    }
}
