package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.device.Stacks;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

/** Pasa de la clave de una receta a su ItemStack y al revés. */
public final class RecipeItems {
    private final Function<String, Optional<ItemStack>> utilities;
    private final Function<ItemStack, Optional<String>> materialId;
    private final Predicate<ItemStack> anyUtilitiesId;
    private final Function<Material, ItemStack> plain;
    private final Stacks stacks;
    private final Function<ItemStack, Optional<String>> potionKey;
    private final Function<String, Optional<ItemStack>> potion;

    /**
     * @param utilities      crea un ítem de Utilities por su id; cada llamada da uno nuevo
     * @param materialId     el id si es un material o un comprimido
     * @param anyUtilitiesId si lleva cualquier id de Utilities
     * @param plain          la pila vanilla sin modificar
     */
    public RecipeItems(Function<String, Optional<ItemStack>> utilities, Function<ItemStack, Optional<String>> materialId,
                       Predicate<ItemStack> anyUtilitiesId, Function<Material, ItemStack> plain, Stacks stacks) {
        this(utilities, materialId, anyUtilitiesId, plain, stacks, s -> Optional.empty(), k -> Optional.empty());
    }

    /**
     * @param potionKey la clave de una poción sin modificar ({@link PotionKeys})
     * @param potion    la poción de esa clave
     */
    public RecipeItems(Function<String, Optional<ItemStack>> utilities, Function<ItemStack, Optional<String>> materialId,
                       Predicate<ItemStack> anyUtilitiesId, Function<Material, ItemStack> plain, Stacks stacks,
                       Function<ItemStack, Optional<String>> potionKey, Function<String, Optional<ItemStack>> potion) {
        this.potionKey = potionKey;
        this.potion = potion;
        this.utilities = utilities;
        this.materialId = materialId;
        this.anyUtilitiesId = anyUtilitiesId;
        this.plain = plain;
        this.stacks = stacks;
    }

    /**
     * Lo que el ítem vale como ingrediente, o null. Un dispositivo, la batería y el medidor nunca valen: gastarlos
     * destruiría lo que guarda su fila. Uno vanilla solo vale sin modificar; el tipo no basta.
     */
    public String keyOf(ItemStack item) {
        if (stacks.empty(item)) return null;
        Optional<String> material = materialId.apply(item);
        if (material.isPresent()) return material.get();
        if (anyUtilitiesId.test(item)) return null;
        return stacks.similar(item, plain.apply(item.getType())) ? item.getType().name() : potionKey.apply(item).orElse(null);
    }

    /** Si es igual a uno recién hecho de esa clave: sin otro nombre, encantamientos ni datos. */
    public boolean clean(ItemStack item, String key) {
        ItemStack fresh = create(key);
        return !stacks.empty(fresh) && stacks.similar(item, fresh);
    }

    /** Lo que vale para un pedido, o null: como {@link #keyOf}, pero tampoco un material con otro nombre. */
    public String exactKey(ItemStack item) {
        String key = keyOf(item);
        return key != null && clean(item, key) ? key : null;
    }

    /** La pila que se enseña, con su cantidad; «nada» en un hueco o con una clave que no se puede crear. */
    public ItemStack icon(Part part) {
        ItemStack item = part.equals(Part.EMPTY) ? null : create(part.key());
        return stacks.empty(item) ? stacks.air() : stacks.withAmount(item, part.amount());
    }

    /**
     * Las pilas reales, sin pasar del máximo de cada una: suman la cantidad exacta o la lista está vacía (una clave
     * que no se puede crear es un error de configuración). Cada pila es una llamada a la fábrica: así cada batería,
     * que va en pilas de 1, tiene su propia reserva.
     */
    public List<ItemStack> outputs(Part part) {
        List<ItemStack> out = new ArrayList<>();
        for (int left = part.amount(); left > 0; ) {
            ItemStack item = create(part.key());
            if (stacks.empty(item)) return List.of();
            int n = Math.min(left, stacks.maxStack(item));
            out.add(stacks.withAmount(item, n));
            left -= n;
        }
        return out;
    }

    /** Una pila nueva, o null. Solo una clave en MAYÚSCULAS es el nombre de un {@code Material}. */
    private ItemStack create(String key) {
        Material m = Material.getMaterial(key);
        return m != null ? plain.apply(m) : (PotionKeys.is(key) ? potion : utilities).apply(key).orElse(null);
    }
}
