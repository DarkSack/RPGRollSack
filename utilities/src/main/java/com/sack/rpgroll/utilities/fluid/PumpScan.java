package com.sack.rpgroll.utilities.fluid;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** El orden en que una bomba mira su zona. */
public final class PumpScan {
    private record Size(int horizontal, int down) {}

    private static final Map<Size, List<int[]>> CACHE = new ConcurrentHashMap<>();

    private PumpScan() {}

    /** Los {x, y, z} de la zona respecto a la bomba, del más cercano al más lejano; no se modifican. */
    public static List<int[]> offsets(int horizontal, int down) {
        return CACHE.computeIfAbsent(new Size(horizontal, down), s -> {
            List<int[]> out = new ArrayList<>();
            for (int y = -down; y <= 0; y++) {
                for (int x = -horizontal; x <= horizontal; x++) {
                    for (int z = -horizontal; z <= horizontal; z++) out.add(new int[] {x, y, z});
                }
            }
            out.sort(Comparator.comparingInt(o -> o[0] * o[0] + o[1] * o[1] + o[2] * o[2])); // estable: empate por y, x, z
            return List.copyOf(out);
        });
    }
}
