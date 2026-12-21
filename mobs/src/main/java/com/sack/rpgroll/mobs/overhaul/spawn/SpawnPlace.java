package com.sack.rpgroll.mobs.overhaul.spawn;

import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/** Dónde nace lo que trae una regla de {@code spawn-rules/} ({@code place:}), esté donde esté el spawn del que cuelga. */
public enum SpawnPlace {

    /** En el suelo, a cielo abierto o bajo las hojas. */
    SURFACE {
        @Override
        Optional<Location> find(World world, int x, int z, int nearY) {
            int ground = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            boolean trunk = world.getBlockAt(x, ground, z).getType().name().endsWith("_LOG");
            return !trunk && stands(world, x, ground + 1, z) ? spot(world, x, ground + 1, z) : Optional.empty();
        }
    },

    /** En el suelo y con techo. */
    CAVE {
        @Override
        Optional<Location> find(World world, int x, int z, int nearY) {
            int roof = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            for (int y = nearY - 6; y <= nearY + 6 && y < roof; y++) {
                if (stands(world, x, y, z)) {
                    return spot(world, x, y, z);
                }
            }
            return Optional.empty();
        }
    },

    /** En agua abierta, hasta ocho bloques bajo la superficie. */
    WATER {
        @Override
        Optional<Location> find(World world, int x, int z, int nearY) {
            int top = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            int deep = 0;
            while (deep < 9 && top - deep >= world.getMinHeight()
                    && world.getBlockAt(x, top - deep, z).getType() == Material.WATER) {
                deep++;
            }
            return deep < 2 ? Optional.empty()
                    : spot(world, x, top - ThreadLocalRandom.current().nextInt(1, deep), z);
        }
    },

    /** De tres a seis bloques sobre lo más alto, copas incluidas. */
    AIR {
        @Override
        Optional<Location> find(World world, int x, int z, int nearY) {
            int top = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING);
            int y = top + ThreadLocalRandom.current().nextInt(3, 7);
            return top >= world.getMinHeight() && y + 1 < world.getMaxHeight()
                    && world.getBlockAt(x, top, z).getType() != Material.BEDROCK ? spot(world, x, y, z)
                            : Optional.empty();
        }
    };

    /** Un sitio en esa columna, o vacío si no lo hay. */
    abstract Optional<Location> find(World world, int x, int z, int nearY);

    /** ¿Hay suelo, y aire para los pies y la cabeza? */
    static boolean stands(World world, int x, int y, int z) {

        if (y <= world.getMinHeight() || y + 2 >= world.getMaxHeight()) {
            return false;
        }
        Block below = world.getBlockAt(x, y - 1, z);
        Block feet = world.getBlockAt(x, y, z);
        Block head = world.getBlockAt(x, y + 1, z);
        return below.isSolid() && below.getType() != Material.BEDROCK
                && feet.isPassable() && !feet.isLiquid() && head.isPassable() && !head.isLiquid();
    }

    private static Optional<Location> spot(World world, int x, int y, int z) {
        return Optional.of(new Location(world, x + 0.5, y, z + 0.5));
    }
}
