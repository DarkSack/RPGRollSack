package com.sack.rpgroll.cooking.crop;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/** La reserva, cuando el hilo no se puede usar: un modelo por planta sobre un bloque invisible. No se guardan en el mundo. */
public final class CropDisplays implements CropSkin {

    /** Plantas por chunk: cada una es una entidad, y a miles bajan los FPS. */
    public static final int MAX_PER_CHUNK = 64;

    private record Shown(ItemDisplay display, String look) {
    }

    private final Function<String, ItemStack> item;
    private final Map<Block, Shown> shown = new HashMap<>();

    public CropDisplays(Function<String, ItemStack> item) {
        this.item = item;
    }

    @Override
    public void show(Block block, String look) {
        if (block.getType() != Material.STRUCTURE_VOID) {
            block.setType(Material.STRUCTURE_VOID, false);
        }
        Shown now = shown.get(block);
        ItemDisplay display = now != null && !now.display().isDead() ? now.display()
                : block.getWorld().spawn(new Location(block.getWorld(), block.getX() + 0.5, block.getY() + 0.5, block.getZ() + 0.5),
                        ItemDisplay.class, d -> d.setPersistent(false));
        display.setItemStack(item.apply(look));
        shown.put(block, new Shown(display, look));
    }

    @Override
    public boolean shows(Block block, String look) {
        Shown now = shown.get(block);
        return now != null && now.look().equals(look) && !now.display().isDead() && block.getType() == Material.STRUCTURE_VOID;
    }

    @Override
    public boolean carries(Block block) {
        return StateSkin.carrier(block);
    }

    @Override
    public void clear(Block block) {
        forget(block);
        block.setType(Material.AIR);
    }

    @Override
    public void forget(Block block) {
        Shown now = shown.remove(block);
        if (now != null) {
            now.display().remove();
        }
    }
}
