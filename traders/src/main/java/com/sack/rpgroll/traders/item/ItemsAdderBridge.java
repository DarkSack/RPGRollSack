package com.sack.rpgroll.traders.item;

import dev.lone.itemsadder.api.CustomStack;

/** {@code itemsadder:<espacio>:<id>}. Comprobado con la API publicada 3.6.3-beta-14, no con el plugin. */
public final class ItemsAdderBridge {

    private ItemsAdderBridge() {
    }

    public static ExternalItems open() {
        return new ExternalItems("itemsadder", CustomStack::getNamespacedIdsInRegistry, id -> {
            CustomStack item = CustomStack.getInstance(id);
            return item == null ? null : item.getItemStack();
        }, stack -> {
            CustomStack item = CustomStack.byItemStack(stack);
            return item == null ? null : item.getNamespacedID();
        });
    }
}
