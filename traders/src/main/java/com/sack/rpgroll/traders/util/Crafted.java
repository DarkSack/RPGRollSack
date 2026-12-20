package com.sack.rpgroll.traders.util;

import org.bukkit.entity.HumanEntity;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.FurnaceInventory;
import org.bukkit.inventory.ItemStack;

/** Bukkit no dice cuántas unidades salen al fabricar, ni bien cuántas se sacan de un horno. */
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
        int room = room(event.getWhoClicked(), result);
        // La última vez puede caber a medias: el juego la hace igual y tira al suelo lo que sobra.
        return times == Integer.MAX_VALUE ? 0 : Math.min(times, Math.ceilDiv(room, yield)) * yield;
    }

    /**
     * Las que se saca de un horno, ahumador o alto horno; 0 si el clic no es en su resultado. FurnaceExtractEvent no
     * sirve: sale una vez por receta usada, así que lo que se saca en dos veces solo cuenta la primera, y lo que salió de
     * dos recetas cuenta doble.
     */
    public static int cooked(InventoryClickEvent event) {
        ItemStack result = event.getCurrentItem();
        if (!(event.getClickedInventory() instanceof FurnaceInventory)
                || event.getSlotType() != InventoryType.SlotType.RESULT || result == null) {
            return 0;
        }
        int amount = result.getAmount();
        return switch (event.getAction()) {
            case PICKUP_ALL, DROP_ALL_SLOT, HOTBAR_SWAP -> amount;
            case PICKUP_HALF -> Math.ceilDiv(amount, 2);
            case DROP_ONE_SLOT -> Math.min(1, amount);
            case MOVE_TO_OTHER_INVENTORY -> Math.min(amount, room(event.getWhoClicked(), result));
            default -> 0;
        };
    }

    private static int room(HumanEntity who, ItemStack item) {
        int room = 0;
        for (ItemStack slot : who.getInventory().getStorageContents()) {
            if (slot == null || slot.getAmount() < 1) {
                room += item.getMaxStackSize();
            } else if (slot.isSimilar(item)) {
                room += Math.max(0, item.getMaxStackSize() - slot.getAmount());
            }
        }
        return room;
    }
}
