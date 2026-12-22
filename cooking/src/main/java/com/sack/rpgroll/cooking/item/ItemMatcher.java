package com.sack.rpgroll.cooking.item;

import com.sack.rpgroll.common.menu.PaymentItems;
import com.sack.rpgroll.cooking.model.ItemRef;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Qué ingrediente es un ítem. Los de Cooking van por su id; los de Minecraft, solo si nadie los ha tocado; los de otros
 * módulos, si son iguales a una muestra recién creada.
 */
public final class ItemMatcher {

    private final Map<ItemRef, ItemStack> samples = new LinkedHashMap<>();

    /** @param external los ingredientes de otros módulos que piden las recetas */
    public ItemMatcher(Collection<ItemRef> external, Function<ItemRef, Optional<ItemStack>> create) {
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
        if (own.isPresent()) {
            return own.map(ItemRef::own);
        }
        // Las muestras, antes: PaymentItems no mira el lore ni el itemName, y otro módulo puede marcar los suyos solo con eso.
        for (Map.Entry<ItemRef, ItemStack> sample : samples.entrySet()) {
            if (sample.getValue().isSimilar(item)) {
                return Optional.of(sample.getKey());
            }
        }
        return PaymentItems.isPlain(item)
                ? Optional.of(new ItemRef(ItemRef.VANILLA, item.getType().name().toLowerCase(Locale.ROOT))) : Optional.empty();
    }

    /** Lo que hay en la mochila y la barra, sin la armadura ni la otra mano. */
    public Map<ItemRef, Integer> count(PlayerInventory inventory) {
        Map<ItemRef, Integer> out = new HashMap<>();
        for (ItemStack item : inventory.getStorageContents()) {
            ref(item).ifPresent(ref -> out.merge(ref, item.getAmount(), Integer::sum));
        }
        return out;
    }
}
