package com.sack.rpgroll.utilities.api;

import org.bukkit.inventory.ItemStack;

/** Acceso al inventario de un dispositivo. */
public interface ItemHandler {
    int size();
    ItemStack get(int slot);                                   // copia; nunca null (AIR)
    int insert(ItemStack stack, boolean simulate);             // devuelve cuántas entraron
    /** Como {@link #insert} pero sin el filtro de entrada del dispositivo; solo para que el propio tipo devuelva sobrantes. */
    default int insertInternal(ItemStack stack, boolean simulate) { return insert(stack, simulate); }
    ItemStack extract(int slot, int amount, boolean simulate); // devuelve lo extraído (AIR si nada)
}
