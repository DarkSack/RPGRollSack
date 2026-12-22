package com.sack.rpgroll.traders.stall;

import com.sack.rpgroll.traders.block.PlacedBlocks;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.IntSupplier;

/** Los cofres comerciales: pasan a la tienda de su puesto lo que ya vende. Solo en el hilo principal. */
public final class StallChests {

    private final StallService stalls;
    private final IntSupplier max;
    private final PlacedBlocks blocks;
    private final Function<String, World> worlds;

    /** @param max hasta cuántas unidades se llena cada línea de una tienda */
    public StallChests(StallService stalls, IntSupplier max, PlacedBlocks blocks, Function<String, World> worlds) {
        this.stalls = stalls;
        this.max = max;
        this.blocks = blocks;
        this.worlds = worlds;
    }

    /** Una pasada, solo donde hay alguien cerca. */
    public void tick() {
        for (Stall s : stalls.all()) {
            World w = s.chest() == null ? null : worlds.apply(s.world());
            if (w == null) {
                continue;
            }
            int x = s.x() + s.chest().getModX();
            int z = s.z() + s.chest().getModZ();
            if (!w.isChunkLoaded(x >> 4, z >> 4)) {
                continue;
            }
            Block b = w.getBlockAt(x, s.y() + s.chest().getModY(), z);
            if (blocks.at(b).isEmpty()) {
                stalls.removeChest(s); // WorldEdit y parecidos no avisan
            } else if (s.shop() != null && b.getState(false) instanceof Container c) {
                restock(s, c.getInventory());
            }
        }
    }

    private void restock(Stall s, Inventory chest) {
        ItemStack[] held = chest.getContents();
        List<ItemStack> goods = Arrays.stream(held).filter(Objects::nonNull).toList();
        int before = units(goods);
        try {
            stalls.shops().restock(s.shop(), goods, max.getAsInt());
        } finally {
            // También si no se pudo guardar la tienda. Volver a ponerlo es lo que marca el chunk para guardarse: sin eso, tras
            // reiniciar estaría en los dos sitios.
            if (units(goods) != before) {
                chest.setContents(held);
            }
        }
    }

    private static int units(List<ItemStack> goods) {
        return goods.stream().mapToInt(ItemStack::getAmount).sum();
    }

    /** Suelta lo que tenga dentro: al romperlo, lo que suelta el bloque se cambia por su objeto y esto se perdería. */
    public static void spill(Block chest) {
        if (chest.getState(false) instanceof Container c) {
            for (ItemStack item : c.getInventory().getContents()) {
                if (item != null) {
                    chest.getWorld().dropItemNaturally(chest.getLocation().add(0.5, 0.5, 0.5), item);
                }
            }
            c.getInventory().clear();
        }
    }
}
