package com.sack.rpgroll.cooking.item;

import io.papermc.paper.persistence.PersistentDataContainerView;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** El estado de un banquete, guardado en su propio ítem: recogerlo y volver a servirlo no lo rellena ni olvida a nadie. */
public final class Feasts {

    private static final NamespacedKey PORTIONS = new NamespacedKey(CookingItems.NAMESPACE, "portions");
    private static final NamespacedKey LEFT = new NamespacedKey(CookingItems.NAMESPACE, "portions_left");
    private static final NamespacedKey GUESTS = new NamespacedKey(CookingItems.NAMESPACE, "guests");
    private static final NamespacedKey SHARED = new NamespacedKey(CookingItems.NAMESPACE, "shared");

    private Feasts() {
    }

    /** Un banquete recién hecho. */
    static void init(ItemMeta meta, int portions) {
        meta.getPersistentDataContainer().set(PORTIONS, PersistentDataType.INTEGER, portions);
    }

    /** Vacío si no es un banquete. */
    public static Optional<Feast> of(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return Optional.empty();
        }
        PersistentDataContainerView data = item.getPersistentDataContainer();
        Integer portions = data.get(PORTIONS, PersistentDataType.INTEGER);
        if (portions == null) {
            return Optional.empty();
        }
        Integer left = data.get(LEFT, PersistentDataType.INTEGER);
        long[] ids = data.get(GUESTS, PersistentDataType.LONG_ARRAY);
        Set<UUID> guests = new HashSet<>();
        for (int i = 0; ids != null && i + 1 < ids.length; i += 2) {
            guests.add(new UUID(ids[i], ids[i + 1]));
        }
        return Optional.of(new Feast(portions, left == null ? portions : left, guests));
    }

    /** Una copia que va así, con sus porciones a la vista. */
    public static ItemStack with(ItemStack item, Feast feast, Component left) {
        ItemStack out = item.clone();
        ItemMeta meta = out.getItemMeta();
        PersistentDataContainer data = meta.getPersistentDataContainer();
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        if (data.has(LEFT, PersistentDataType.INTEGER)) {
            lore.removeFirst(); // la cuenta de antes; debajo puede ir la fecha
        }
        lore.addFirst(left);
        data.set(LEFT, PersistentDataType.INTEGER, feast.left());
        data.set(GUESTS, PersistentDataType.LONG_ARRAY, feast.guests().stream()
                .flatMapToLong(id -> java.util.stream.LongStream.of(id.getMostSignificantBits(), id.getLeastSignificantBits())).toArray());
        meta.lore(lore);
        out.setItemMeta(meta);
        return out;
    }

    /** Una copia marcada como comida en compañía. Solo viaja en el aviso de que se come; nadie la recibe. */
    public static ItemStack shared(ItemStack item) {
        ItemStack out = item.clone();
        ItemMeta meta = out.getItemMeta();
        meta.getPersistentDataContainer().set(SHARED, PersistentDataType.BOOLEAN, true);
        out.setItemMeta(meta);
        return out;
    }

    public static boolean isShared(ItemStack item) {
        return item.hasItemMeta() && item.getPersistentDataContainer().has(SHARED, PersistentDataType.BOOLEAN);
    }
}
