package com.sack.rpgroll.utilities.materials;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.machine.Upgrades;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Materiales técnicos y bloques comprimidos. Como en RPGRoll-Items, el material base es {@code PAPER}; un comprimido
 * lleva el bloque de su base para verse bien en la mano, pero no se coloca (lo para {@link VanillaGuardListener}).
 * La identidad vive solo en el PDC, con la misma clave que los dispositivos.
 */
public class MaterialItems {
    static final String NAMESPACE = "rpgroll_utilities";

    private final LangManager lang;
    private final Map<String, Material> carriers = new LinkedHashMap<>();

    public MaterialItems(LangManager lang, MaterialsConfig config) {
        this.lang = lang;
        config.tiers().keySet().forEach(id -> carriers.put(id, Material.PAPER));
        for (Material base : config.bases()) {
            for (int n = 1; n <= CompressionRecipes.LEVELS; n++) {
                carriers.put(compressedId(base, n), base);
            }
        }
    }

    public static String compressedId(Material base, int level) {
        return "compressed_" + base.name().toLowerCase(Locale.ROOT) + "_x" + level;
    }

    /** Los materiales y después los comprimidos, de x1 a x5 por base. */
    public List<String> ids() {
        return List.copyOf(carriers.keySet());
    }

    public boolean has(String id) {
        return carriers.containsKey(id);
    }

    public ItemStack create(String id, int amount) {
        Material carrier = carriers.get(id);
        if (carrier == null) {
            throw new IllegalArgumentException("Material desconocido: " + id);
        }
        ItemStack item = new ItemStack(carrier, amount);
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(UtilitiesItems.ID_KEY, PersistentDataType.STRING, id);
        meta.setItemModel(new NamespacedKey(NAMESPACE, id));
        meta.displayName(lang.component("material." + id + ".name"));
        if (Upgrades.IDS.contains(id) || Upgrades.FILTER.equals(id)) {
            meta.setMaxStackSize(1); // una por ranura de la máquina
        }
        item.setItemMeta(meta);
        return item;
    }

    /** El id si es uno de estos materiales; un dispositivo (mismo PDC) da vacío. */
    public Optional<String> idOf(ItemStack item) {
        // Sin getItemMeta: copia el meta entero y esto lo llaman las máquinas en cada tick
        String id = item == null || !item.hasItemMeta() ? null
                : item.getPersistentDataContainer().get(UtilitiesItems.ID_KEY, PersistentDataType.STRING);
        return carriers.containsKey(id) ? Optional.of(id) : Optional.empty();
    }
}
