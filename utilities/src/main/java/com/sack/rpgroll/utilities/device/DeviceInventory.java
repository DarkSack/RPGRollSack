package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.api.ItemHandler;
import org.bukkit.inventory.ItemStack;

/** Inventario de un dispositivo; solo el hilo principal lo toca. */
public final class DeviceInventory implements ItemHandler {
    private final ItemStack[] slots;
    private final Stacks stacks;
    /** Bytes serializados por ranura; null = sin calcular. Solo se invalida la ranura que cambia. */
    private final byte[][] cache;
    /** El contenido cambió desde el último volcado; independiente de {@link Device#dirty}. */
    private boolean changed;
    /** Cuántas veces se serializó una pila (para las pruebas). */
    int serializations;

    public DeviceInventory(int size, Stacks stacks) {
        this.slots = new ItemStack[size];
        this.stacks = stacks;
        this.cache = new byte[size][];
    }

    /** Qué puede entrar en cada ranura; null = todo. Lo pone el dispositivo según su tipo. */
    private java.util.function.BiPredicate<Integer, ItemStack> filter;

    public void setFilter(java.util.function.BiPredicate<Integer, ItemStack> filter) { this.filter = filter; }

    public boolean changed() { return changed; }

    public void setChanged(boolean c) { changed = c; }

    private void touch(int slot) {
        cache[slot] = null;
        changed = true;
    }

    @Override public int size() { return slots.length; }

    @Override public ItemStack get(int slot) {
        ItemStack s = slots[slot];
        return s == null ? stacks.air() : stacks.withAmount(s, s.getAmount());
    }

    @Override public int insert(ItemStack stack, boolean simulate) {
        return put(stack, simulate, filter);
    }

    @Override public int insertInternal(ItemStack stack, boolean simulate) {
        return put(stack, simulate, null);
    }

    private int put(ItemStack stack, boolean simulate, java.util.function.BiPredicate<Integer, ItemStack> filter) {
        if (stacks.empty(stack)) {
            return 0;
        }
        ItemStack[] t = simulate ? slots.clone() : slots; // las pilas se reemplazan, nunca se mutan
        int left = stack.getAmount();
        int max = stacks.maxStack(stack);
        for (int i = 0; i < t.length && left > 0; i++) {
            if (t[i] != null && stacks.similar(t[i], stack) && (filter == null || filter.test(i, stack))) {
                int add = Math.min(left, max - t[i].getAmount());
                if (add > 0) {
                    t[i] = stacks.withAmount(t[i], t[i].getAmount() + add);
                    if (!simulate) touch(i);
                    left -= add;
                }
            }
        }
        for (int i = 0; i < t.length && left > 0; i++) {
            if (t[i] == null && (filter == null || filter.test(i, stack))) {
                int add = Math.min(left, max);
                t[i] = stacks.withAmount(stack, add);
                if (!simulate) touch(i);
                left -= add;
            }
        }
        return stack.getAmount() - left;
    }

    @Override public ItemStack extract(int slot, int amount, boolean simulate) {
        ItemStack s = slots[slot];
        if (s == null || amount <= 0) {
            return stacks.air();
        }
        int take = Math.min(amount, s.getAmount());
        if (!simulate) {
            slots[slot] = take == s.getAmount() ? null : stacks.withAmount(s, s.getAmount() - take);
            touch(slot);
        }
        return stacks.withAmount(s, take);
    }

    /** Una entrada por ranura; null = vacía. */
    public byte[][] snapshot() {
        byte[][] out = new byte[slots.length][];
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] != null && cache[i] == null) {
                cache[i] = stacks.toBytes(slots[i]);
                serializations++;
            }
            out[i] = slots[i] == null ? null : cache[i];
        }
        return out;
    }

    public void load(byte[][] data) {
        for (int i = 0; i < slots.length; i++) {
            slots[i] = i < data.length && data[i] != null ? stacks.fromBytes(data[i]) : null;
            cache[i] = null; // lo cargado se re-serializa si cambia; no se confía en bytes de otra versión
        }
    }
}
