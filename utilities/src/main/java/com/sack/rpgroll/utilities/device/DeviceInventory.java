package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.api.ItemHandler;
import org.bukkit.inventory.ItemStack;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.function.IntPredicate;
import java.util.function.Predicate;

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

    Stacks stacks() { return stacks; }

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

    /** Como {@link #insert(ItemStack, boolean)}, y además solo en esas ranuras. */
    public int insert(ItemStack stack, boolean simulate, IntPredicate only) {
        return put(stack, simulate, (i, s) -> only.test(i) && (filter == null || filter.test(i, s)));
    }

    /** Cuánto hay de eso en las primeras {@code end} ranuras. */
    public int count(ItemStack like, int end) {
        int n = 0;
        for (int i = 0; i < end; i++) if (slots[i] != null && stacks.similar(slots[i], like)) n += slots[i].getAmount();
        return n;
    }

    @Override public int insertInternal(ItemStack stack, boolean simulate) {
        return put(stack, simulate, null);
    }

    /**
     * Mete todas las pilas en las ranuras [from, to), sin filtro, o no mete nada. Para la salida de una máquina.
     *
     * @return si caben todas
     */
    public boolean insertAll(List<ItemStack> add, int from, int to, boolean simulate) {
        ItemStack[] t = slots.clone(); // las pilas se reemplazan, nunca se mutan
        Set<Integer> touched = new HashSet<>();
        for (ItemStack s : add) {
            if (fill(t, s, stacks, Objects::isNull, i -> i >= from && i < to, touched::add) < s.getAmount()) return false;
        }
        if (!simulate) {
            touched.forEach(i -> {
                slots[i] = t[i];
                touch(i);
            });
        }
        return true;
    }

    private int put(ItemStack stack, boolean simulate, java.util.function.BiPredicate<Integer, ItemStack> filter) {
        if (stacks.empty(stack)) {
            return 0;
        }
        ItemStack[] t = simulate ? slots.clone() : slots; // las pilas se reemplazan, nunca se mutan
        return fill(t, stack, stacks, Objects::isNull, i -> filter == null || filter.test(i, stack),
                simulate ? i -> {} : this::touch);
    }

    /**
     * Mete la pila en {@code t}, primero en las similares y después en los huecos, y devuelve cuánto entró. Lo usan
     * los dispositivos y las mesas. Las pilas de {@code t} se reemplazan, nunca se mutan.
     *
     * @param hole    qué es un hueco: aquí solo null; en el inventario de un jugador, también una pila vacía
     * @param accepts si la ranura admite la pila
     * @param changed recibe cada ranura justo después de cambiarla
     */
    public static int fill(ItemStack[] t, ItemStack stack, Stacks stacks, Predicate<ItemStack> hole,
            IntPredicate accepts, IntConsumer changed) {
        int left = stack.getAmount();
        int max = stacks.maxStack(stack);
        for (int i = 0; i < t.length && left > 0; i++) {
            if (!hole.test(t[i]) && t[i].getAmount() < max && stacks.similar(t[i], stack) && accepts.test(i)) {
                int add = Math.min(left, max - t[i].getAmount());
                t[i] = stacks.withAmount(t[i], t[i].getAmount() + add);
                changed.accept(i);
                left -= add;
            }
        }
        for (int i = 0; i < t.length && left > 0; i++) {
            if (hole.test(t[i]) && accepts.test(i)) {
                int add = Math.min(left, max);
                t[i] = stacks.withAmount(stack, add);
                changed.accept(i);
                left -= add;
            }
        }
        return stack.getAmount() - left;
    }

    /** Lo pone tal cual en esa ranura; vacío la vacía. Para el menú de un cofre, que ya sabe lo que había. */
    public void set(int slot, ItemStack s) {
        slots[slot] = stacks.empty(s) ? null : stacks.withAmount(s, s.getAmount());
        touch(slot);
    }

    /** Todo eso, junto y desde la primera ranura, en lugar de lo que hay; falso y nada cambia si no cabe. */
    public boolean rearrange(List<ItemStack> all) {
        ItemStack[] t = new ItemStack[slots.length];
        for (ItemStack s : all) {
            if (fill(t, s, stacks, Objects::isNull, i -> true, i -> { }) < s.getAmount()) return false;
        }
        for (int i = 0; i < t.length; i++) {
            slots[i] = t[i];
            touch(i);
        }
        return true;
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
        for (int i = 0; i < slots.length; i++) out[i] = bytes(i);
        return out;
    }

    /** Distingue lo que hay en esa ranura de cualquier otra cosa, con sus datos y su cantidad; 0 si está vacía. */
    public int fingerprint(int slot) {
        return java.util.Arrays.hashCode(bytes(slot)); // 0 con null
    }

    private byte[] bytes(int slot) {
        if (slots[slot] == null) return null;
        if (cache[slot] == null) {
            cache[slot] = stacks.toBytes(slots[slot]);
            serializations++;
        }
        return cache[slot];
    }

    public void load(byte[][] data) {
        for (int i = 0; i < slots.length; i++) {
            slots[i] = i < data.length && data[i] != null ? stacks.fromBytes(data[i]) : null;
            cache[i] = null; // lo cargado se re-serializa si cambia; no se confía en bytes de otra versión
        }
    }
}
