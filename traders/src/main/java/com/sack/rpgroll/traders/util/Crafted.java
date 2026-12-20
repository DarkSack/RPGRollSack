package com.sack.rpgroll.traders.util;

import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.inventory.ItemStack;

/** Bukkit no dice cuántas unidades salen al fabricar. */
public final class Crafted {

    private Crafted() {
    }

    /** Las que de verdad salen: una vez la receta, o con Mayús las que den los ingredientes y el sitio. */
    public static int amount(CraftItemEvent event) {
        ItemStack result = event.getInventory().getResult();
        if (event.getAction() == InventoryAction.NOTHING || result == null || result.getAmount() < 1) {
            return 0;
        }
        int yield = result.getAmount();
        if (event.getAction() != InventoryAction.MOVE_TO_OTHER_INVENTORY) {
            return yield;
        }
        int times = Integer.MAX_VALUE;
        for (ItemStack ingredient : event.getInventory().getMatrix()) {
            if (ingredient != null && ingredient.getAmount() > 0) {
                times = Math.min(times, ingredient.getAmount());
            }
        }
        int room = 0;
        for (ItemStack slot : event.getWhoClicked().getInventory().getStorageContents()) {
            if (slot == null || slot.getAmount() < 1) {
                room += result.getMaxStackSize();
            } else if (slot.isSimilar(result)) {
                room += Math.max(0, result.getMaxStackSize() - slot.getAmount());
            }
        }
        // La última vez puede caber a medias: el juego la hace igual y tira al suelo lo que sobra.
        return times == Integer.MAX_VALUE ? 0 : Math.min(times, Math.ceilDiv(room, yield)) * yield;
    }
}
