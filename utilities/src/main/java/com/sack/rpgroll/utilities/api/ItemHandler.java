package com.sack.rpgroll.utilities.api;

import org.bukkit.inventory.ItemStack;

/** Acceso al inventario de un dispositivo. */
public interface ItemHandler {
    int size();
    ItemStack get(int slot);                                   // copia; nunca null (AIR)
    int insert(ItemStack stack, boolean simulate);             // devuelve cuántas entraron
    ItemStack extract(int slot, int amount, boolean simulate); // devuelve lo extraído (AIR si nada)
}
