package com.sack.rpgroll.cooking.item;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Equippable;
import com.sack.rpgroll.common.item.SellValue;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Quality;
import com.sack.rpgroll.cooking.plan.Effort;
import com.sack.rpgroll.cooking.registry.ContentRegistry;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Los ítems de Cooking. Todos llevan el mismo material, que en vanilla no se come, ni se coloca, ni arde, ni sirve en ninguna
 * receta; lo que son va en el PDC, y lo que hacen, en sus componentes.
 */
public final class CookingItems {

    public static final String NAMESPACE = "rpgroll_cooking";
    private static final NamespacedKey ID = new NamespacedKey(NAMESPACE, "id");
    private static final Material BASE = Material.TRIAL_KEY;

    private final ContentRegistry content;
    private final Effort effort;
    private final String language;
    private final boolean packServed;
    private final Function<ItemRef, Optional<ItemStack>> external;
    private final Function<Quality, Component> qualityLine;
    private final Map<String, Double> prices;

    /**
     * @param packServed si el paquete de recursos se sirve; si no, cada ítem lleva el aspecto de su material vanilla
     * @param external   crea un ítem que no es de Cooking, para los recipientes
     * @param qualityLine cómo se lee una calidad en la descripción
     * @param prices     lo que paga por uno común quien compra de todo, por id
     */
    public CookingItems(ContentRegistry content, Effort effort, String language, boolean packServed,
            Function<ItemRef, Optional<ItemStack>> external, Function<Quality, Component> qualityLine,
            Map<String, Double> prices) {
        this.content = content;
        this.effort = effort;
        this.language = language;
        this.packServed = packServed;
        this.external = external;
        this.qualityLine = qualityLine;
        this.prices = Map.copyOf(prices);
    }

    public Optional<ItemStack> create(ItemRef ref, int amount) {
        if (ref.isOwn()) {
            return create(ref.id(), amount);
        }
        Optional<ItemStack> item = external.apply(ref);
        item.ifPresent(i -> i.setAmount(amount));
        return item;
    }

    public Optional<ItemStack> create(String id, int amount) {
        return content.item(id).map(def -> build(def, amount));
    }

    private ItemStack build(CookItem def, int amount) {
        ItemStack item = new ItemStack(BASE, amount);
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(ID, PersistentDataType.STRING, def.id());
        meta.itemName(Component.text(def.name(language)));
        meta.setItemModel(packServed ? new NamespacedKey(NAMESPACE, def.kind() == ItemKind.PAGE ? "recipe_page" : def.id())
                : NamespacedKey.minecraft(def.fallback().toLowerCase(Locale.ROOT)));
        meta.setMaxStackSize(def.maxStack());
        if (def.durability() > 0 && meta instanceof Damageable damageable) {
            damageable.setMaxDamage(def.durability());
        }
        price(meta, def, Quality.COMMON);
        if (def.portions() > 0) {
            Feasts.init(meta, def.portions());
        }
        item.setItemMeta(meta);
        if (def.kind() == ItemKind.APRON) {
            item.setData(DataComponentTypes.EQUIPPABLE, Equippable.equippable(EquipmentSlot.CHEST)
                    .assetId(Key.key(packServed ? NAMESPACE : "minecraft", packServed ? "apron" : "leather")));
        }
        Edible edible = Edible.of(def, effort);
        if (edible != null) {
            edible.apply(item, edible.remainder() == null ? null : create(edible.remainder(), 1).orElse(null));
        }
        return item;
    }

    private void price(ItemMeta meta, CookItem def, Quality quality) {
        double base = prices.getOrDefault(def.id(), 0.0);
        if (base > 0) {
            meta.getPersistentDataContainer().set(SellValue.KEY, PersistentDataType.DOUBLE, base * quality.factor);
        }
    }

    /** El mismo con esa calidad, si es de los que la llevan. Uno común queda como siempre: así se apila con los de antes. */
    public ItemStack graded(ItemStack item, Quality quality) {
        CookItem def = quality == Quality.COMMON ? null : id(item).flatMap(content::item).filter(Qualities::graded).orElse(null);
        if (def == null) {
            return item;
        }
        ItemStack out = item.clone();
        ItemMeta meta = out.getItemMeta();
        meta.getPersistentDataContainer().set(Qualities.KEY, PersistentDataType.INTEGER, quality.ordinal());
        price(meta, def, quality);
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.addFirst(qualityLine.apply(quality)); // la fecha, si la lleva, sigue la última
        meta.lore(lore);
        out.setItemMeta(meta);
        Edible edible = Edible.of(def, effort);
        if (edible != null) {
            edible.feed(out, quality.factor);
        }
        return out;
    }

    /** El id, si es un ítem de Cooking. */
    public static Optional<String> id(ItemStack item) {
        // Sin getItemMeta, que copia el meta entero: esto se llama por cada hueco del inventario.
        return item == null || !item.hasItemMeta() ? Optional.empty()
                : Optional.ofNullable(item.getPersistentDataContainer().get(ID, PersistentDataType.STRING));
    }

    /** Una copia con {@code uses} usos menos, o null si se rompe. */
    public static ItemStack damageUtensil(ItemStack utensil, int uses) {
        ItemStack out = utensil.clone();
        if (!(out.getItemMeta() instanceof Damageable meta) || !meta.hasMaxDamage()) {
            return out;
        }
        int damage = meta.getDamage() + uses;
        if (damage >= meta.getMaxDamage()) {
            return null;
        }
        meta.setDamage(damage);
        out.setItemMeta(meta);
        return out;
    }
}
