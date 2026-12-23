package com.sack.rpgroll.cooking.crop;

import org.bukkit.Material;
import org.bukkit.block.Block;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** La forma de un árbol frutal: siempre la misma, para saber dónde cuelga la fruta. */
final class Trees {

    private static final int TRUNK = 4;
    /** Bajo la copa, a mano desde el suelo. */
    private static final int[][] FRUITS = {{2, 1}, {-1, 2}, {-2, -1}, {1, -2}};

    private Trees() {
    }

    /** Sus bloques, o vacío si alguno está ocupado o en un chunk sin cargar. */
    static Optional<Map<Block, Material>> cells(Block sapling, Crop.TreeShape shape) {
        Map<Block, Material> out = new LinkedHashMap<>();
        for (int dy = 0; dy < TRUNK; dy++) {
            out.put(at(sapling, 0, dy, 0), shape.log());
        }
        for (int dy = TRUNK - 1; dy <= TRUNK + 1; dy++) {
            int r = dy > TRUNK ? 1 : 2;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (r == 1 || Math.abs(dx) + Math.abs(dz) < 4) {
                        if (!sapling.getWorld().isChunkLoaded(sapling.getX() + dx >> 4, sapling.getZ() + dz >> 4)) {
                            return Optional.empty();
                        }
                        out.putIfAbsent(at(sapling, dx, dy, dz), shape.leaves());
                    }
                }
            }
        }
        List<Block> needed = new ArrayList<>(out.keySet());
        needed.addAll(fruits(sapling));
        boolean free = sapling.getY() + TRUNK + 1 < sapling.getWorld().getMaxHeight()
                && needed.stream().allMatch(b -> b.equals(sapling) || CropService.free(b));
        return free ? Optional.of(out) : Optional.empty();
    }

    static List<Block> fruits(Block sapling) {
        List<Block> out = new ArrayList<>();
        for (int[] at : FRUITS) {
            out.add(at(sapling, at[0], TRUNK - 2, at[1]));
        }
        return out;
    }

    private static Block at(Block b, int dx, int dy, int dz) {
        return b.getWorld().getBlockAt(b.getX() + dx, b.getY() + dy, b.getZ() + dz);
    }
}
