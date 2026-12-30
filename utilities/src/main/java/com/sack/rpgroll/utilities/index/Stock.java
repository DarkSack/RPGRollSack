package com.sack.rpgroll.utilities.index;

import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.recipe.RecipeRegistry;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/** Lo que hay entre varios cofres, junto por objeto. */
public final class Stock {
    public enum Order { AMOUNT, NAME }

    /** @param item una unidad; {@code far}, cuánto del total está en cofres sin cargar */
    public record Line(ItemStack item, long total, int chests, long far) {}

    private static final class Entry {
        final ItemStack item;
        final String text;
        final Map<BlockPos, Long> where = new HashMap<>();
        long total;
        long far;

        Entry(ItemStack item, String text) {
            this.item = item;
            this.text = text;
        }
    }

    private final Stacks stacks;
    private final Function<ItemStack, ?> key;
    private final Function<ItemStack, String> text;
    private final Map<Object, Entry> entries = new HashMap<>();
    private final Map<BlockPos, Set<Entry>> chests = new HashMap<>();
    private final Set<BlockPos> far = new HashSet<>();

    /**
     * @param key  igual para dos pilas que se apilan
     * @param text por lo que se encuentra y se ordena un objeto, su nombre antes; se pide una vez por objeto
     */
    public Stock(Stacks stacks, Function<ItemStack, ?> key, Function<ItemStack, String> text) {
        this.stacks = stacks;
        this.key = key;
        this.text = text;
    }

    /** Sustituye lo anterior de ese cofre. */
    public void put(BlockPos chest, List<ItemStack> contents, boolean far) {
        forget(chest);
        Set<Entry> mine = new HashSet<>();
        for (ItemStack s : contents) {
            if (stacks.empty(s)) continue;
            Entry e = entries.computeIfAbsent(key.apply(s), k -> {
                ItemStack one = stacks.withAmount(s, 1);
                return new Entry(one, RecipeRegistry.fold(text.apply(one)));
            });
            e.total += s.getAmount();
            if (far) e.far += s.getAmount();
            e.where.merge(chest, (long) s.getAmount(), Long::sum);
            mine.add(e);
        }
        chests.put(chest, mine);
        if (far) this.far.add(chest);
    }

    public void forget(BlockPos chest) {
        Set<Entry> mine = chests.remove(chest);
        if (mine == null) return;
        boolean was = far.remove(chest);
        for (Entry e : mine) {
            long n = e.where.remove(chest);
            e.total -= n;
            if (was) e.far -= n;
            if (e.where.isEmpty()) entries.remove(key.apply(e.item));
        }
    }

    /** Lo que contiene todas las palabras de {@code query}, sin tildes ni mayúsculas. */
    public List<Line> lines(String query, Order order) {
        List<Entry> all = new ArrayList<>();
        for (Entry e : entries.values()) if (RecipeRegistry.contains(e.text, RecipeRegistry.fold(query))) all.add(e);
        Comparator<Entry> name = Comparator.comparing(e -> e.text);
        all.sort(order == Order.NAME ? name : Comparator.comparingLong((Entry e) -> -e.total).thenComparing(name));
        return all.stream().map(e -> new Line(e.item, e.total, e.where.size(), e.far)).toList();
    }

    /** Dónde hay de eso: los cargados antes y, entre ellos, el que menos tenga. */
    public List<BlockPos> holding(ItemStack what) {
        Entry e = entries.get(key.apply(what));
        if (e == null) return List.of();
        return e.where.entrySet().stream()
                .sorted(Comparator.comparing((Map.Entry<BlockPos, Long> x) -> far.contains(x.getKey())).thenComparing(Map.Entry::getValue))
                .map(Map.Entry::getKey).toList();
    }

    /** Cuánto hay de eso en ese cofre. */
    public long amount(BlockPos chest, ItemStack what) {
        Entry e = entries.get(key.apply(what));
        return e == null ? 0 : e.where.getOrDefault(chest, 0L);
    }

    /** Cuánto hay de todo lo que cumpla eso. */
    public long total(Predicate<ItemStack> what) {
        return entries.values().stream().filter(e -> what.test(e.item)).mapToLong(e -> e.total).sum();
    }

    /** Cuánto hay de cada clave; lo que no da ninguna no cuenta. */
    public Map<String, Long> keys(Function<ItemStack, String> keyOf) {
        Map<String, Long> out = new HashMap<>();
        for (Entry e : entries.values()) {
            String k = keyOf.apply(e.item);
            if (k != null) out.merge(k, e.total, Long::sum);
        }
        return out;
    }

    /** Si ese cofre está en la suma. */
    public boolean knows(BlockPos chest) {
        return chests.containsKey(chest);
    }

    /** Si ese cofre se sumó como lejano. */
    public boolean far(BlockPos chest) {
        return far.contains(chest);
    }
}
