package com.sack.rpgroll.traders.item;

import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Lo que el intercambio necesita del inventario del jugador (solo el almacenamiento, sin armadura ni mano izquierda). */
public interface TradeInventory {

    int count(ItemRef ref);

    /** ¿Cabe {@code toAdd} después de quitar {@code freedBy}? Se simula sin tocar el inventario. */
    boolean canFit(List<ItemStack> toAdd, List<ItemStackDef> freedBy);

    /** Quita {@code amount} unidades y devuelve las pilas exactas quitadas. */
    List<ItemStack> take(ItemRef ref, int amount);

    /** Mete las pilas y devuelve lo que no cupo. */
    List<ItemStack> give(List<ItemStack> stacks);
}
