package com.sack.rpgroll.cooking.item;

import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Lo que guarda la bolsa de ingredientes. Va escrito en ella, y se lee y se escribe en cada movimiento: no hay otra copia que se
 * pueda quedar atrás.
 *
 * @param write los ítems, en bytes
 */
public record Bags(Function<List<ItemStack>, byte[]> write, Function<byte[], List<ItemStack>> read) {

    public static final int SLOTS = 9;
    private static final NamespacedKey INSIDE = new NamespacedKey(CookingItems.NAMESPACE, "inside");

    /** Vacío si sus datos no se entienden: entonces no se toca. */
    public Optional<List<ItemStack>> inside(ItemStack bag) {
        byte[] bytes = bag.getPersistentDataContainer().get(INSIDE, PersistentDataType.BYTE_ARRAY);
        try {
            return Optional.of(bytes == null ? new ArrayList<>() : new ArrayList<>(read.apply(bytes)));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    /** La misma bolsa con eso dentro. */
    public ItemStack with(ItemStack bag, List<ItemStack> items, Component line) {
        ItemStack out = bag.clone();
        ItemMeta meta = out.getItemMeta();
        if (items.isEmpty()) {
            meta.getPersistentDataContainer().remove(INSIDE);
        } else {
            meta.getPersistentDataContainer().set(INSIDE, PersistentDataType.BYTE_ARRAY, write.apply(items));
        }
        meta.lore(items.isEmpty() ? null : List.of(line));
        out.setItemMeta(meta);
        return out;
    }

    /** Mete lo que quepa de {@code item} y devuelve cuánto no cupo. */
    public static int add(List<ItemStack> inside, ItemStack item) {
        int left = item.getAmount();
        for (int i = 0; i < inside.size() && left > 0; i++) {
            ItemStack at = inside.get(i);
            int n = at.isSimilar(item) ? Math.min(left, at.getMaxStackSize() - at.getAmount()) : 0;
            if (n > 0) {
                inside.set(i, amount(at, at.getAmount() + n));
                left -= n;
            }
        }
        if (left > 0 && inside.size() < SLOTS) {
            inside.add(amount(item, left));
            left = 0;
        }
        return left;
    }

    public static ItemStack amount(ItemStack item, int amount) {
        ItemStack out = item.clone();
        out.setAmount(amount);
        return out;
    }
}
