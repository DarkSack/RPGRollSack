package com.sack.rpgroll.utilities.device;

import org.bukkit.inventory.ItemStack;

/** Todo lo que toca un ItemStack real: sin servidor no se puede crear uno, así que las pruebas lo sustituyen. */
public interface Stacks {
    boolean empty(ItemStack s);
    boolean similar(ItemStack a, ItemStack b);
    int maxStack(ItemStack s);
    ItemStack withAmount(ItemStack s, int amount); // copia
    byte[] toBytes(ItemStack s);
    ItemStack fromBytes(byte[] b);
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
