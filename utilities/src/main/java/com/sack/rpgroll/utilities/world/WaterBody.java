package com.sack.rpgroll.utilities.world;

import com.sack.rpgroll.utilities.device.BlockPos;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

/** Cuánta agua hay junta. */
final class WaterBody {
    private static final int REACH = 5;

    private WaterBody() {}

    /** Las fuentes unidas a {@code start} por sus caras, a cinco bloques como mucho; deja de contar al llegar a {@code enough}. */
    static int count(BlockPos start, int enough, Predicate<BlockPos> source) {
        if (!source.test(start)) return 0;
        Set<BlockPos> seen = new HashSet<>(Set.of(start));
        Deque<BlockPos> open = new ArrayDeque<>(seen);
        int found = 1;
        while (!open.isEmpty() && found < enough) {
            for (BlockPos p : open.poll().neighbours()) {
                if (far(p, start) || !seen.add(p) || !source.test(p)) continue;
                open.add(p);
                if (++found >= enough) break;
            }
        }
        return found;
    }

    private static boolean far(BlockPos p, BlockPos start) {
        return Math.abs(p.x() - start.x()) > REACH || Math.abs(p.y() - start.y()) > REACH || Math.abs(p.z() - start.z()) > REACH;
    }
}
