package com.sack.rpgroll.dungeons.engine;

import com.sack.rpgroll.dungeons.core.DungeonBounds;
import com.sack.rpgroll.dungeons.core.DungeonPoint;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Dónde aparece una criatura de la sala: repartidas alrededor de la entrada, no encima de los jugadores. Solo
 * vale un sitio que se vea desde la entrada y con suelo: una criatura al otro lado de la pared dejaría la sala
 * sin terminar. Si la sala es pequeña o rara, el punto de entrada de siempre.
 */
public final class SpawnSpots {

    private static final int ATTEMPTS = 12;
    private static final double MIN_DISTANCE = 3;
    private static final double MAX_DISTANCE = 8;
    /** Lo que se deja libre hasta la pared, para que no aparezca metida en ella. */
    private static final double WALL_MARGIN = 1.5;
    private static final int MAX_DROP = 3;

    private SpawnSpots() {
    }

    static Location near(Location entry, DungeonBounds bounds, RandomGenerator random) {

        World world = entry.getWorld();

        if (world == null) {
            return entry;
        }

        Location eyes = entry.clone().add(0, 1.2, 0);

        for (int i = 0; i < ATTEMPTS; i++) {

            double angle = random.nextDouble() * Math.PI * 2;
            Vector direction = new Vector(Math.cos(angle), 0, Math.sin(angle));
            RayTraceResult wall = world.rayTraceBlocks(eyes, direction, MAX_DISTANCE + WALL_MARGIN,
                    FluidCollisionMode.NEVER, true);
            double reach = wall == null ? MAX_DISTANCE
                    : Math.min(MAX_DISTANCE, wall.getHitPosition().distance(eyes.toVector()) - WALL_MARGIN);

            if (reach < MIN_DISTANCE) {
                continue;
            }

            double distance = MIN_DISTANCE + random.nextDouble() * (reach - MIN_DISTANCE);
            Location spot = onGround(entry.clone().add(direction.multiply(distance)));

            if (spot != null && (bounds.isEmpty() || bounds.containsBlock(DungeonPoint.fromLocation(spot)))) {
                return spot;
            }
        }

        return entry;
    }

    /**
     * Un sitio al azar dentro de la caja con suelo sólido y dos bloques de aire encima (los guardianes de una ruina
     * natural), o null si no lo encuentra.
     */
    public static Location inBox(World world, BoundingBox box, RandomGenerator random) {

        int minX = (int) Math.floor(box.getMinX());
        int minY = (int) Math.floor(box.getMinY());
        int minZ = (int) Math.floor(box.getMinZ());
        int maxX = (int) Math.ceil(box.getMaxX()) - 1;
        int maxY = (int) Math.ceil(box.getMaxY()) - 1;
        int maxZ = (int) Math.ceil(box.getMaxZ()) - 1;

        for (int i = 0; i < ATTEMPTS * 2; i++) {

            int x = minX + random.nextInt(maxX - minX + 1);
            int z = minZ + random.nextInt(maxZ - minZ + 1);
            List<Integer> standing = new ArrayList<>();

            // Toda la columna: en una ruina enterrada el primer hueco desde arriba sería la superficie.
            for (int y = minY + 1; y < maxY; y++) {
                if (!world.getBlockAt(x, y - 1, z).isPassable() && world.getBlockAt(x, y, z).isPassable()
                        && world.getBlockAt(x, y + 1, z).isPassable()) {
                    standing.add(y);
                }
            }

            if (!standing.isEmpty()) {
                int y = standing.get(random.nextInt(standing.size()));
                return new Location(world, x + 0.5, y, z + 0.5);
            }
        }

        return null;
    }

    /** Baja hasta el suelo, o null si no hay sitio para estar de pie o el suelo queda muy abajo. */
    private static Location onGround(Location spot) {

        World world = spot.getWorld();
        int x = spot.getBlockX();
        int z = spot.getBlockZ();

        for (int y = spot.getBlockY(); y >= spot.getBlockY() - MAX_DROP; y--) {
            if (!world.getBlockAt(x, y, z).isPassable() || !world.getBlockAt(x, y + 1, z).isPassable()) {
                return null;
            }
            if (!world.getBlockAt(x, y - 1, z).isPassable()) {
                return new Location(world, x + 0.5, y, z + 0.5, spot.getYaw(), spot.getPitch());
            }
        }

        return null;
    }
}
