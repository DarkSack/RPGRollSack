package com.sack.rpgroll.dungeons.instance;

import com.sack.rpgroll.common.structure.BlockSource;
import com.sack.rpgroll.common.structure.SourceBlock;

import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Qué escribir, en orden y por tandas: de abajo arriba, capa a capa. Coordenadas relativas al origen de la plantilla.
 * Con caja de limpieza se recorre toda la caja (la de la plantilla unida a la de limpieza) y lo que la plantilla no
 * trae se escribe como aire; sin ella, solo los bloques de la plantilla.
 */
public final class PastePlan {

    /** @param data nulo = aire; {@code tile} trae el contenido de cofres, carteles, etc. */
    public record Write(int x, int y, int z, BlockData data, BlockState tile) {
    }

    private final Map<Long, SourceBlock> byPos = new HashMap<>();
    private final List<SourceBlock> only;
    private final int width;
    private final int length;
    private final int minY;
    private final int total;
    private int next;

    /**
     * @param clearBox ancho, alto, largo e Y mínima (relativa al origen) de la caja a dejar limpia; nula = solo la
     *                 plantilla
     */
    public PastePlan(BlockSource source, int[] clearBox) {

        if (clearBox == null) {
            only = new ArrayList<>(source.blocks());
            only.sort(Comparator.comparingInt(SourceBlock::y).thenComparingInt(SourceBlock::z)
                    .thenComparingInt(SourceBlock::x));
            width = length = minY = 0;
            total = only.size();
            return;
        }

        only = null;
        width = Math.max(source.width(), clearBox[0]);
        length = Math.max(source.length(), clearBox[2]);
        minY = Math.min(0, clearBox[3]);
        int maxY = Math.max(source.height(), clearBox[3] + clearBox[1]);
        total = width * length * (maxY - minY);
        for (SourceBlock b : source.blocks()) {
            byPos.put(key(b.x(), b.y(), b.z()), b);
        }
    }

    public List<Write> next(int budget) {

        List<Write> out = new ArrayList<>(Math.min(budget, total - next));
        while (out.size() < budget && next < total) {
            int i = next++;
            if (only != null) {
                SourceBlock b = only.get(i);
                out.add(new Write(b.x(), b.y(), b.z(), b.data(), b.tile()));
                continue;
            }
            int layer = width * length;
            int y = minY + i / layer;
            int z = (i % layer) / width;
            int x = (i % layer) % width;
            SourceBlock b = byPos.get(key(x, y, z));
            out.add(b == null ? new Write(x, y, z, null, null) : new Write(x, y, z, b.data(), b.tile()));
        }
        return out;
    }

    public boolean done() {
        return next >= total;
    }

    public int total() {
        return total;
    }

    public int written() {
        return next;
    }

    private static long key(int x, int y, int z) {
        return ((long) (y + 4096) << 42) | ((long) x << 21) | z;
    }
}
