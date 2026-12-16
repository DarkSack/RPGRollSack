package com.sack.rpgroll.mobs.overhaul.action;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Qué celdas puede ocupar un bloque temporal (nieve, magma, púas): nada si
 * {@code mobGriefing} es falso o si la explosión en curso se quedó sin
 * bloques tras las protecciones; nunca una celda protegida; solo aire si
 * {@code onlyAir}; como mucho {@code max}.
 */
public final class TempBlockPlan {

    private TempBlockPlan() {
    }

    public static List<int[]> cells(List<int[]> candidates, Set<Long> protectedOrRemoved, boolean mobGriefing,
            boolean onlyAir, Predicate<int[]> isAir, int max) {

        List<int[]> result = new ArrayList<>();

        if (!mobGriefing || !ExplosionScope.blocksAllowed() || max <= 0) {
            return result;
        }

        for (int[] cell : candidates) {
            if (result.size() >= max) {
                break;
            }
            if (protectedOrRemoved.contains(key(cell[0], cell[1], cell[2]))) {
                continue;
            }
            if (onlyAir && !isAir.test(cell)) {
                continue;
            }
            result.add(cell);
        }

        return result;
    }

    /** Clave compacta de una celda (x, z de 26 bits con signo; y de 12). */
    public static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

}
