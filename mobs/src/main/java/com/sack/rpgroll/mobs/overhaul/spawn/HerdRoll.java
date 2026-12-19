package com.sack.rpgroll.mobs.overhaul.spawn;

import java.util.SplittableRandom;

/**
 * Sorteo por zona de 2×2 chunks ({@code spawn.roll: herd}): el mismo número para toda la manada y para quien
 * aparezca después allí, sin guardar nada.
 */
public final class HerdRoll {

    private HerdRoll() {
    }

    /** @param salt lo que se sortea, para que dos variantes no salgan siempre en las mismas zonas */
    public static double value(long worldSeed, int chunkX, int chunkZ, String salt) {
        long zone = ((long) (chunkX >> 1) << 32) ^ ((chunkZ >> 1) & 0xffffffffL);
        long mixed = new SplittableRandom(zone ^ ((long) salt.hashCode() << 17)).nextLong();
        return new SplittableRandom(worldSeed ^ mixed).nextDouble();
    }
}
