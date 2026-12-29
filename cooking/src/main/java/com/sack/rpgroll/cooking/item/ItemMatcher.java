package com.sack.rpgroll.cooking.item;

import com.sack.rpgroll.cooking.model.ItemRef;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Qué ingrediente es un ítem. Los de Cooking van por su id; los demás, si son iguales a una muestra recién creada: así no se
 * gasta uno de Minecraft con nombre, lore o datos de otro plugin.
 */
public final class ItemMatcher {

    /** Lo que es cualquier comida pasada: solo vale de compost. */
    static final ItemRef SPOILED = ItemRef.own("spoiled_food");

    /** Lo marca RPGRoll-Ranching en lo que da un animal. */
    private static final NamespacedKey RANCHING = new NamespacedKey("rpgrollranching", "product-type");

    private final Map<ItemRef, ItemStack> samples = new LinkedHashMap<>();
    private final Map<ItemRef, Optional<ItemStack>> vanilla = new HashMap<>();
    private final Function<ItemRef, Optional<ItemStack>> create;
    private final Predicate<ItemStack> spoiled;

    /**
     * @param external los ingredientes de otros módulos que piden las recetas
     * @param spoiled  si está pasado: entonces solo es comida pasada
     */
    public ItemMatcher(Collection<ItemRef> external, Function<ItemRef, Optional<ItemStack>> create, Predicate<ItemStack> spoiled) {
        this.spoiled = spoiled;
        this.create = create;
        for (ItemRef ref : external) {
            create.apply(ref).ifPresent(sample -> samples.put(ref, sample));
        }
    }

    public boolean matches(ItemStack item, ItemRef ref) {
        return ref(item).filter(ref::equals).isPresent();
    }

    /** Vacío si no vale como ingrediente. */
    public Optional<ItemRef> ref(ItemStack item) {
        if (item == null || item.isEmpty()) {
            return Optional.empty();
        }
        Optional<String> own = CookingItems.id(item);
        if (own.isPresent() && spoiled.test(item)) {
            return Optional.of(SPOILED);
        }
        if (own.isPresent()) {
            return Feasts.of(item).filter(Feast::started).isPresent() ? Optional.empty() : own.map(ItemRef::own);
        }
        if (item.hasItemMeta() && item.getPersistentDataContainer().has(RANCHING, PersistentDataType.STRING)) {
            return Optional.of(new ItemRef(ItemRef.VANILLA, item.getType().name().toLowerCase(Locale.ROOT))); // leche, huevo o carne de un rancho
        }
        for (Map.Entry<ItemRef, ItemStack> sample : samples.entrySet()) {
            if (sample.getValue().isSimilar(item)) {
                return Optional.of(sample.getKey());
            }
        }
        ItemRef ref = new ItemRef(ItemRef.VANILLA, item.getType().name().toLowerCase(Locale.ROOT));
        return !item.hasItemMeta() || vanilla.computeIfAbsent(ref, create).filter(sample -> sample.isSimilar(item)).isPresent()
                ? Optional.of(ref) : Optional.empty();
    }

    /** Lo que era al encargarlo, aunque se haya pasado en la cola. */
    public Optional<ItemRef> paid(ItemStack item) {
        return CookingItems.id(item).map(ItemRef::own).or(() -> ref(item));
    }

    /** Lo que hay en la mochila y la barra, sin la armadura ni la otra mano. */
    public Map<ItemRef, Integer> count(PlayerInventory inventory) {
        return count(Arrays.asList(inventory.getStorageContents()));
    }

    public Map<ItemRef, Integer> count(Collection<ItemStack> items) {
        Map<ItemRef, Integer> out = new HashMap<>();
        for (ItemStack item : items) {
            ref(item).ifPresent(ref -> out.merge(ref, item.getAmount(), Integer::sum));
        }
        return out;
    }
}
