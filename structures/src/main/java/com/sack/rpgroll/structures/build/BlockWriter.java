package com.sack.rpgroll.structures.build;

import com.sack.rpgroll.common.structure.SourceBlock;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;

/** Acceso al mundo del motor de construcción; separado para probar el motor sin servidor. Hilo principal. */
public interface BlockWriter {

    /** Lo que hay ahora en una posición. */
    record BlockInfo(Material type, boolean replaceable, BlockData data) {
    }

    boolean chunkLoaded(String world, int x, int z);

    BlockInfo read(String world, int x, int y, int z);

    void write(String world, int x, int y, int z, SourceBlock b);

    /** ¿Tiene ese bloque un estado propio (cofre con ítems, cartel con texto...) que {@link #write} perdería? */
    default boolean keepsState(String world, int x, int y, int z) {
        return false;
    }

    /** El de verdad, sobre Paper. Fino a propósito: no se puede probar sin servidor. */
    static BlockWriter bukkit() {
        return new BlockWriter() {
            @Override
            public boolean chunkLoaded(String world, int x, int z) {
                World w = Bukkit.getWorld(world);
                return w != null && w.isChunkLoaded(x >> 4, z >> 4);
            }

            @Override
            public BlockInfo read(String world, int x, int y, int z) {
                Block b = Bukkit.getWorld(world).getBlockAt(x, y, z);
                return new BlockInfo(b.getType(), b.isReplaceable(), b.getBlockData());
            }

            @Override
            public boolean keepsState(String world, int x, int y, int z) {
                return Bukkit.getWorld(world).getBlockAt(x, y, z).getState(false) instanceof TileState;
            }

            @Override
            public void write(String world, int x, int y, int z, SourceBlock s) {
                Block b = Bukkit.getWorld(world).getBlockAt(x, y, z);
                if (s.tile() == null) {
                    // Sin físicas no se cambia nada alrededor; pero un líquido escrito así se queda quieto (no corre
                    // nunca), y una pared puesta así junto al agua no la avisa (sigue corriendo hacia donde ya no hay
                    // hueco): las granjas con agua no funcionan. El líquido y lo que se pone pegado a él, con físicas.
                    Material m = s.data().getMaterial();
                    b.setBlockData(s.data(), m == Material.WATER || m == Material.LAVA || nextToLiquid(b));
                    return;
                }
                // El tile guarda el BlockData SIN girar: la copia lleva el girado antes de escribirse (una sola escritura).
                BlockState copy = s.tile().copy(b.getLocation());
                copy.setBlockData(s.data());
                copy.update(true, false);
            }

            private static boolean nextToLiquid(Block b) {
                for (org.bukkit.block.BlockFace f : new org.bukkit.block.BlockFace[]{org.bukkit.block.BlockFace.NORTH,
                        org.bukkit.block.BlockFace.SOUTH, org.bukkit.block.BlockFace.EAST,
                        org.bukkit.block.BlockFace.WEST, org.bukkit.block.BlockFace.UP,
                        org.bukkit.block.BlockFace.DOWN}) {
                    if (b.getRelative(f).isLiquid()) {
                        return true;
                    }
                }
                return false;
            }
        };
    }
}
