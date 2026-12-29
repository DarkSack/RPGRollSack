package com.sack.rpgroll.utilities.store;

import com.sack.rpgroll.utilities.device.Stacks;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Las formas de un material que van y vuelven sin pérdida, de menor a mayor y con cuántas unidades vale cada una. Solo hilo principal. */
public final class Compacting {
    public record Form(ItemStack item, long units) {}

    /** Con {@code ratio} pequeños se hace uno grande, y al revés. */
    public record Pair(ItemStack small, ItemStack big, int ratio) {}

    /** Cuántas enseña un cajón. */
    public static final int SHOWN = 3;
    /** Una cadena que diera vueltas acaba aquí. */
    private static final int LONGEST = 12;

    private final Supplier<List<Pair>> source;
    private final Stacks stacks;
    private List<Pair> pairs;
    private int version;

    /** @param source se lee la primera vez que hace falta y tras cada {@link #reload} */
    public Compacting(Supplier<List<Pair>> source, Stacks stacks) {
        this.source = source;
        this.stacks = stacks;
    }

    /** Cambiaron las recetas. */
    public void reload() {
        pairs = null;
        version++;
    }

    /** Cambia con cada {@link #reload}. */
    public int version() { return version; }

    /** Como mucho tres, con {@code s} entre ellas; vacía si no tiene otra forma. */
    public List<Form> of(ItemStack s) {
        LinkedList<Form> chain = new LinkedList<>(from(s));
        if (chain.isEmpty()) return List.of();
        int at = 0;
        for (Pair p = pair(x -> stacks.similar(x.big(), s)); p != null && at < LONGEST; at++) {
            chain.addFirst(new Form(stacks.withAmount(p.small(), 1), 1));
            for (int i = 1; i < chain.size(); i++) chain.set(i, new Form(chain.get(i).item(), chain.get(i).units() * p.ratio()));
            ItemStack small = p.small();
            p = pair(x -> stacks.similar(x.big(), small));
        }
        if (chain.size() < 2) return List.of();
        int first = Math.clamp(at - 1, 0, Math.max(0, chain.size() - SHOWN));
        return relative(chain.subList(first, Math.min(chain.size(), first + SHOWN)));
    }

    /** De ella hacia arriba, y ella vale uno. */
    public List<Form> from(ItemStack s) {
        List<Form> out = new ArrayList<>();
        ItemStack is = stacks.withAmount(s, 1);
        long units = 1;
        while (out.size() < LONGEST) {
            out.add(new Form(is, units));
            ItemStack now = is;
            Pair p = pair(x -> stacks.similar(x.small(), now));
            if (p == null) break;
            is = stacks.withAmount(p.big(), 1);
            units *= p.ratio();
        }
        return out;
    }

    private static List<Form> relative(List<Form> some) {
        long one = some.getFirst().units();
        return some.stream().map(f -> new Form(f.item(), f.units() / one)).toList();
    }

    private Pair pair(Predicate<Pair> which) {
        if (pairs == null) pairs = List.copyOf(source.get());
        for (Pair p : pairs) if (which.test(p)) return p;
        return null;
    }
}
