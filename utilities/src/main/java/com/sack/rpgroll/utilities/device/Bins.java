package com.sack.rpgroll.utilities.device;

import com.sack.rpgroll.utilities.device.DeviceRow.BinAmount;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Los compartimentos de un dispositivo: un objeto y cuánto hay de él, sin tope de pila. Solo el hilo principal los toca.
 * <p>
 * Uno que su tipo ya no tiene, o cuyo objeto no se pudo leer, está escondido: no admite ni da nada, pero se conserva en
 * {@link #snapshot()}. Por encima de su capacidad (la bajó un YAML) solo se vacía.
 */
public final class Bins {
    /** {@code item}: una unidad, o null si no se pudo leer. */
    private record Content(ItemStack item, byte[] bytes, long amount) {}

    private final List<Long> capacities;
    private final Stacks stacks;
    private final Map<Integer, Content> content = new HashMap<>();
    private boolean changed;

    public Bins(List<Long> capacities, Stacks stacks) {
        this.capacities = List.copyOf(capacities);
        this.stacks = stacks;
    }

    public int size() { return capacities.size(); }

    /** Una unidad de lo que guarda, aunque esté a cero; vacío si no es de nada. */
    public ItemStack item(int bin) {
        Content c = content.get(bin);
        return c == null || c.item() == null ? stacks.air() : stacks.withAmount(c.item(), 1);
    }

    public long amount(int bin) {
        Content c = content.get(bin);
        return c == null || c.item() == null ? 0 : c.amount();
    }

    public long capacity(int bin) { return has(bin) ? capacities.get(bin) : 0; }

    /** Si es de eso, aunque esté a cero. */
    public boolean holds(int bin, ItemStack what) {
        Content c = has(bin) ? content.get(bin) : null;
        return c != null && c.item() != null && stacks.similar(c.item(), what);
    }

    /** Si no es de nada. */
    public boolean free(int bin) { return has(bin) && !content.containsKey(bin); }

    /** Cuánto entró, o entraría con {@code simulate}. Uno libre se queda con ese objeto. */
    public long add(int bin, ItemStack what, long n, boolean simulate) {
        if (n <= 0 || stacks.empty(what) || !free(bin) && !holds(bin, what)) return 0;
        long in = Math.min(n, Math.max(0, capacity(bin) - amount(bin)));
        if (simulate || in == 0) return in;
        Content c = content.get(bin);
        ItemStack one = c == null ? stacks.withAmount(what, 1) : c.item();
        content.put(bin, new Content(one, c == null ? stacks.toBytes(one) : c.bytes(), amount(bin) + in));
        changed = true;
        return in;
    }

    /** Cuánto salió; con {@code keep}, a cero sigue siendo de eso. */
    public long remove(int bin, long n, boolean keep) {
        long out = has(bin) ? Math.min(n, amount(bin)) : 0;
        if (out <= 0) return 0;
        Content c = content.get(bin);
        if (out == c.amount() && !keep) content.remove(bin);
        else content.put(bin, new Content(c.item(), c.bytes(), c.amount() - out));
        changed = true;
        return out;
    }

    /** Si está a cero, deja de ser de nada. */
    public void release(int bin) {
        Content c = content.get(bin);
        if (!has(bin) || c == null || c.item() == null || c.amount() > 0) return;
        content.remove(bin);
        changed = true;
    }

    private boolean has(int bin) { return bin >= 0 && bin < capacities.size(); }

    /** Si cambió desde la última vez que se dio por guardado. */
    public boolean changed() { return changed; }

    public void setChanged(boolean c) { changed = c; }

    /** Todo, con lo escondido y los que están a cero. */
    public Map<Integer, BinAmount> snapshot() {
        Map<Integer, BinAmount> out = new HashMap<>();
        content.forEach((bin, c) -> out.put(bin, new BinAmount(c.bytes(), c.amount())));
        return out;
    }

    /** Lo guardado. No marca cambios. */
    public void load(Map<Integer, BinAmount> saved) {
        content.clear();
        saved.forEach((bin, a) -> content.put(bin, new Content(read(a.item()), a.item(), a.amount())));
    }

    private ItemStack read(byte[] bytes) {
        try {
            ItemStack s = stacks.fromBytes(bytes);
            return stacks.empty(s) ? null : s;
        } catch (RuntimeException e) { // de una versión de Minecraft que ya no lo entiende: escondido, no perdido
            return null;
        }
    }
}
