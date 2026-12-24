package com.sack.rpgroll.mobs.flight;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.Vector;

/** Lo que quien vuela pregunta al terreno. */
public class Sky {

    private static final int FAR = 24;
    /** A cuántos bloques ve lo que tiene delante. */
    private static final double AHEAD = 2;

    /** Bloques entre ese punto y el suelo, o el agua; {@value #FAR} si no lo hay cerca. */
    public double below(Location at) {
        World world = at.getWorld();
        int x = at.getBlockX();
        int z = at.getBlockZ();
        for (int y = at.getBlockY(); y > at.getBlockY() - FAR && y >= world.getMinHeight(); y--) {
            if (!free(world.getBlockAt(x, y, z))) {
                return Math.max(0, at.getY() - y - 1);
            }
        }
        return FAR;
    }

    /** Bloques libres por encima de alguien de ese alto. */
    public double above(Location feet, double height) {
        World world = feet.getWorld();
        int from = (int) Math.ceil(feet.getY() + height);
        for (int up = 0; up < FAR && from + up < world.getMaxHeight(); up++) {
            if (!free(world.getBlockAt(feet.getBlockX(), from + up, feet.getBlockZ()))) {
                return up;
            }
        }
        return FAR;
    }

    /** ¿Se daría contra algo si sigue por ahí? */
    public boolean blocked(Location feet, double height, Vector motion) {
        Vector flat = new Vector(motion.getX(), 0, motion.getZ());
        if (flat.lengthSquared() < 1e-4) {
            return false;
        }
        Location ahead = feet.clone().add(flat.normalize().multiply(AHEAD));
        for (double up = 0; up < height; up++) {
            if (!free(ahead.clone().add(0, up, 0).getBlock())) {
                return true;
            }
        }
        return false;
    }

    /** El suelo de debajo, o {@code null} si no lo hay cerca o ese punto está dentro de un bloque. */
    public Location floor(Location at) {
        return !free(at.getBlock()) || below(at) >= FAR ? null : ground(at);
    }

    /** El suelo de debajo de ese punto. */
    public Location ground(Location at) {
        Location down = at.clone();
        down.setY(at.getY() - below(at));
        return down;
    }

    private static boolean free(Block block) {
        return block.isPassable() && !block.isLiquid();
    }

}
