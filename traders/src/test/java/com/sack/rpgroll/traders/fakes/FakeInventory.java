package com.sack.rpgroll.traders.fakes;

import com.sack.rpgroll.traders.item.OwnItems;
import com.sack.rpgroll.traders.item.TradeInventory;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Inventario contado por {@code tipo:id}; ítems vanilla y objetos propios. */
public final class FakeInventory implements TradeInventory {

    public final Map<String, Integer> counts = new TreeMap<>();
    public boolean full;
    /** Cuántas unidades caben. */
    public int room = Integer.MAX_VALUE;
    /** Solo cabe algo si antes sale algo. */
    public boolean fitsOnlyInFreed;
    public RuntimeException failOnGive;
    public Runnable onGive;

    public FakeInventory with(String ref, int amount) {
        counts.merge(ItemRef.parse(ref).toString(), amount, Integer::sum);
        return this;
    }

    public int get(String ref) {
        return counts.getOrDefault(ItemRef.parse(ref).toString(), 0);
    }

    static String key(ItemStack s) {
        return OwnItems.id(s).isPresent() ? "traders:" + OwnItems.id(s).get() : "minecraft:" + s.getType().name().toLowerCase(Locale.ROOT);
    }

    @Override
    public int count(ItemRef ref) {
        return counts.getOrDefault(ref.toString(), 0);
    }

    @Override
    public boolean canFit(List<ItemStack> toAdd, List<ItemStackDef> freedBy) {
        return !full && toAdd.stream().mapToInt(ItemStack::getAmount).sum() <= room && (!fitsOnlyInFreed || !freedBy.isEmpty());
    }

    @Override
    public List<ItemStack> take(ItemRef ref, int amount) {
        int have = count(ref);
        int n = Math.min(have, amount);
        counts.put(ref.toString(), have - n);
        return n == 0 ? List.of() : List.of(ref.type().equals("traders") ? Stacks.own(Material.PAPER, ref.id(), n) : Stacks.plain(Material.valueOf(ref.id().toUpperCase(Locale.ROOT)), n));
    }

    @Override
    public List<ItemStack> give(List<ItemStack> stacks) {
        if (onGive != null) {
            onGive.run();
        }
        if (failOnGive != null) {
            throw failOnGive;
        }
        if (full) {
            return new ArrayList<>(stacks);
        }
        for (ItemStack s : stacks) {
            counts.merge(key(s), s.getAmount(), Integer::sum);
        }
        return List.of();
    }
}
