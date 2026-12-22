package com.sack.rpgroll.cooking.crop;

import org.bukkit.block.Block;

/** Un bloque dentro de su chunk: x y z van de 0 a 15. */
public record Cell(int x, int y, int z) {

    public static Cell of(Block block) {
        return new Cell(block.getX() & 15, block.getY(), block.getZ() & 15);
    }
}
