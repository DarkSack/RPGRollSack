package com.sack.rpgroll.utilities.disk;

import com.sack.rpgroll.utilities.device.DeviceRow.BinAmount;
import com.sack.rpgroll.utilities.device.Stacks;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongSupplier;

/**
 * Lo de dentro de un disco: hasta {@link #LINES} objetos distintos, contado en bytes. Lo que no se pudo leer se conserva y ocupa lo
 * suyo, pero no se enseña ni sale. Solo hilo principal.
 */
public final class Disk {
    public static final int LINES = 63;
    /** Lo que cuesta cada objeto distinto, y cuántas unidades caben en un byte. */
    private static final int HEADER = 8;
    private static final int PER_BYTE = 8;

    /** {@code item}: una unidad, o null si no se pudo leer. */
    private record Line(ItemStack item, byte[] bytes, long amount) {}

    private final UUID id;
    private final String type;
    private final LongSupplier bytes;
    private final Stacks stacks;
    private final Function<ItemStack, ?> same;
    private final Map<Integer, Line> lines = new HashMap<>();
    private final Map<Object, Integer> where = new HashMap<>();
    private long used;

    // Lo que lleva DiskStore
    String key;
    UUID drive;
    UUID holder;
    Long lostAt;
    /** Las líneas que la base no tiene al día; con {@code whole}, todas. */
    final TreeSet<Integer> changed = new TreeSet<>();
    boolean whole = true;
    Consumer<Disk> touched = d -> { };

    /**
     * @param bytes su tamaño, que puede cambiar con la configuración; 0 si ya no hay discos así
     * @param same  lo mismo para dos objetos que se apilarían entre sí, y para nada más
     */
    public Disk(UUID id, String type, LongSupplier bytes, String key, Stacks stacks, Function<ItemStack, ?> same) {
        this.id = id;
        this.type = type;
        this.bytes = bytes;
        this.key = key;
        this.stacks = stacks;
        this.same = same;
    }

    public UUID id() { return id; }
    public String type() { return type; }
    public String key() { return key; }

    /** Dónde está puesto; null si está fuera. */
    public UUID drive() { return drive; }

    public long bytes() { return bytes.getAsLong(); }
    public long used() { return used; }

    /** Cuántos objetos distintos, también los que no se pueden leer. */
    public int lines() { return lines.size(); }

    /** Una unidad; vacío si la línea está libre. */
    public ItemStack item(int line) {
        Line l = lines.get(line);
        return l == null || l.item() == null ? stacks.air() : stacks.withAmount(l.item(), 1);
    }

    public long amount(int line) {
        Line l = lines.get(line);
        return l == null || l.item() == null ? 0 : l.amount();
    }

    /** La línea que tiene eso; -1 si ninguna. */
    public int find(ItemStack s) { return where.getOrDefault(same.apply(s), -1); }

    /** Cuánto cabe de un objeto nuevo en esos bytes libres. */
    static long most(long free) { return Math.max(0, free - HEADER) * PER_BYTE; }

    /** Cuánto entró, o entraría con {@code simulate}. */
    public long add(ItemStack s, long n, boolean simulate) {
        if (n <= 0 || stacks.empty(s)) return 0;
        int line = find(s);
        long free = bytes() - used;
        if (free < 0 || line < 0 && lines.size() >= LINES) return 0;
        long had = line < 0 ? 0 : lines.get(line).amount();
        long most = line < 0 ? most(free) : (size(had) + free) * PER_BYTE - had;
        long in = Math.min(n, Math.max(0, most));
        if (simulate || in == 0) return in;
        if (line < 0) {
            line = 0;
            while (lines.containsKey(line)) line++;
            ItemStack one = stacks.withAmount(s, 1);
            set(line, new Line(one, stacks.toBytes(one), in));
        } else {
            Line l = lines.get(line);
            set(line, new Line(l.item(), l.bytes(), had + in));
        }
        return in;
    }

    /** Cuánto salió; a cero, la línea queda libre. */
    public long remove(int line, long n) {
        long out = Math.min(n, amount(line));
        if (out <= 0) return 0;
        Line l = lines.get(line);
        set(line, out == l.amount() ? null : new Line(l.item(), l.bytes(), l.amount() - out));
        return out;
    }

    private void set(int line, Line now) {
        put(line, now);
        changed.add(line);
        touched.accept(this);
    }

    private void put(int line, Line now) {
        Line was = now == null ? lines.remove(line) : lines.put(line, now);
        if (was != null) used -= HEADER + size(was.amount());
        if (now != null) used += HEADER + size(now.amount());
        if (now == null) {
            if (was.item() != null) where.remove(same.apply(was.item()));
        } else if (was == null && now.item() != null) {
            where.put(same.apply(now.item()), line);
        }
    }

    private static long size(long amount) { return (amount + PER_BYTE - 1) / PER_BYTE; }

    /** Lo guardado. No marca cambios. */
    public void load(Map<Integer, BinAmount> saved) {
        saved.forEach((line, a) -> put(line, new Line(read(a.item()), a.item(), a.amount())));
        whole = false;
    }

    public Map<Integer, BinAmount> snapshot() {
        Map<Integer, BinAmount> out = new HashMap<>();
        lines.forEach((line, l) -> out.put(line, new BinAmount(l.bytes(), l.amount())));
        return out;
    }

    /** Lo que tiene ahora cada una de esas líneas; null si está libre. */
    Map<Integer, BinAmount> snapshot(Iterable<Integer> some) {
        Map<Integer, BinAmount> out = new HashMap<>();
        for (int line : some) {
            Line l = lines.get(line);
            out.put(line, l == null ? null : new BinAmount(l.bytes(), l.amount()));
        }
        return out;
    }

    private ItemStack read(byte[] b) {
        try {
            ItemStack s = stacks.fromBytes(b);
            return stacks.empty(s) ? null : s;
        } catch (RuntimeException e) { // de una versión de Minecraft que ya no lo entiende: escondido, no perdido
            return null;
        }
    }
}
