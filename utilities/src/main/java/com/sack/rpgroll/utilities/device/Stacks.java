package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.machine.Filter;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.inventory.ItemStack;

import java.util.Set;

/** Todo lo que toca un ItemStack real: sin servidor no se puede crear uno, así que las pruebas lo sustituyen. */
public interface Stacks {
    boolean empty(ItemStack s);
    boolean similar(ItemStack a, ItemStack b);
    int maxStack(ItemStack s);
    ItemStack withAmount(ItemStack s, int amount); // copia
    byte[] toBytes(ItemStack s);
    ItemStack fromBytes(byte[] b);
    /** Copia de uno sin esas partes, para comparar. */
    default ItemStack without(ItemStack s, Set<Filter.Part> parts) {
        ItemStack c = withAmount(s, 1);
        for (Filter.Part p : parts) {
            switch (p) {
                case NAME -> c.unsetData(DataComponentTypes.CUSTOM_NAME);
                case ENCHANTMENTS -> {
                    c.unsetData(DataComponentTypes.ENCHANTMENTS);
                    c.unsetData(DataComponentTypes.STORED_ENCHANTMENTS);
                }
                case WEAR -> c.resetData(DataComponentTypes.DAMAGE);
            }
        }
        c.resetData(DataComponentTypes.REPAIR_COST); // lo sube el yunque al poner nombre, encantar o reparar
        return c;
    }
    /** Si lleva otros objetos dentro: una caja o un saco que no están vacíos. */
    default boolean carries(ItemStack s) {
        var box = s.getData(DataComponentTypes.CONTAINER);
        var sack = s.getData(DataComponentTypes.BUNDLE_CONTENTS);
        return box != null && box.contents().stream().anyMatch(i -> !i.isEmpty()) || sack != null && !sack.contents().isEmpty();
    }
    ItemStack air(); // «nada»: nunca null

    Stacks BUKKIT = new Stacks() {
        @Override public boolean empty(ItemStack s) { return s == null || s.isEmpty(); }
        @Override public boolean similar(ItemStack a, ItemStack b) { return a.isSimilar(b); }
        @Override public int maxStack(ItemStack s) { return s.getMaxStackSize(); }
        @Override public ItemStack withAmount(ItemStack s, int amount) {
            ItemStack c = s.clone();
            c.setAmount(amount);
            return c;
        }
        @Override public byte[] toBytes(ItemStack s) { return s.serializeAsBytes(); }
        @Override public ItemStack fromBytes(byte[] b) { return ItemStack.deserializeBytes(b); }
        @Override public ItemStack air() { return ItemStack.empty(); }
    };
}
