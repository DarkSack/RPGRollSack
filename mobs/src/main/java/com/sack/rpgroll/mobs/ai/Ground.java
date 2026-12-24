package com.sack.rpgroll.mobs.ai;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.EnumSet;
import java.util.Set;

/** Sitios a los que puede ir una criatura sin caerse, quemarse ni ahogarse. */
final class Ground {

    private static final int[] STEPS = {0, 1, -1, 2, -2, 3, -3};
    private static final Set<Material> HARMFUL = EnumSet.of(Material.LAVA, Material.FIRE, Material.SOUL_FIRE,
            Material.MAGMA_BLOCK, Material.CACTUS, Material.SWEET_BERRY_BUSH, Material.WITHER_ROSE, Material.POWDER_SNOW,
            Material.CAMPFIRE, Material.SOUL_CAMPFIRE, Material.COBWEB, Material.POINTED_DRIPSTONE);

    private Ground() {
    }

    /** El hueco de esa columna con suelo firme, cerca de su altura, o {@code null}. */
    static Location spot(World world, Vec goal, boolean swims) {

        int x = (int) Math.floor(goal.x());
        int z = (int) Math.floor(goal.z());
        if (!world.isChunkLoaded(x >> 4, z >> 4)) {
            return null;
        }
        int y = (int) Math.floor(goal.y());
        for (int step : STEPS) {
            Block feet = world.getBlockAt(x, y + step, z);
            if (stands(feet, swims)) {
                return new Location(world, goal.x(), y + step, goal.z());
            }
        }
        return null;
    }

    /** ¿Cabe ahí algo que vuela? */
    static boolean open(World world, Vec goal) {
        int x = (int) Math.floor(goal.x());
        int z = (int) Math.floor(goal.z());
        return world.isChunkLoaded(x >> 4, z >> 4)
                && world.getBlockAt(x, (int) Math.floor(goal.y()), z).isPassable();
    }

    private static boolean stands(Block feet, boolean swims) {
        Block head = feet.getRelative(0, 1, 0);
        Block floor = feet.getRelative(0, -1, 0);
        if (HARMFUL.contains(feet.getType()) || HARMFUL.contains(head.getType()) || HARMFUL.contains(floor.getType())
                || !feet.isPassable() || !head.isPassable()) {
            return false;
        }
        return feet.isLiquid() ? swims : !floor.isPassable();
    }

    /** ¿Ve el jugador a quien esté de pie ahí? */
    static boolean exposed(Player player, Location feet) {
        Location eye = player.getEyeLocation();
        Vector line = feet.toVector().add(new Vector(0, 1.2, 0)).subtract(eye.toVector());
        double length = line.length();
        if (length < 0.1) {
            return true;
        }
        RayTraceResult hit = eye.getWorld().rayTraceBlocks(eye, line.normalize(), length,
                org.bukkit.FluidCollisionMode.NEVER, true);
        return hit == null;
    }

}
