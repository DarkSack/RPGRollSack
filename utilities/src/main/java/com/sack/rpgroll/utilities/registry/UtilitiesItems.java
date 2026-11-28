package com.sack.rpgroll.utilities.registry;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.api.DeviceType;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Optional;
import java.util.UUID;

/** Ítem de un dispositivo; su identidad vive solo en el PDC. */
public final class UtilitiesItems {
    private static final String NAMESPACE = "rpgroll_utilities";
    private static final NamespacedKey ID_KEY = new NamespacedKey(NAMESPACE, "id");

    private static final NamespacedKey DEVICE_KEY = new NamespacedKey(NAMESPACE, "device");

    private final LangManager lang;

    public UtilitiesItems(LangManager lang) {
        this.lang = lang;
    }

    /** Nombre visible de un tipo: {@code device.<id>.name} si el idioma lo tiene; si no, el id. */
    public static String typeName(LangManager lang, String id) {
        String key = "device." + id + ".name";
        String name = lang.raw(key);
        return key.equals(name) ? id : name;
    }

    public ItemStack create(DeviceType type, int amount) {
        ItemStack item = new ItemStack(type.carrier(), amount);
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(ID_KEY, PersistentDataType.STRING, type.id());
        meta.setItemModel(new NamespacedKey(NAMESPACE, type.id()));
        meta.displayName(lang.component("device." + type.id() + ".name"));
        item.setItemMeta(meta);
        return item;
    }

    /** Ítem de un dispositivo ya existente (roto): lleva su UUID y el contenido sigue en la base. */
    public ItemStack createBound(DeviceType type, UUID deviceId) {
        ItemStack item = create(type, 1);
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(DEVICE_KEY, PersistentDataType.STRING, deviceId.toString());
        item.setItemMeta(meta);
        return item;
    }

    /** El UUID del dispositivo al que está ligado el ítem; vacío en un ítem nuevo. */
    public Optional<UUID> boundId(ItemStack item) {
        ItemMeta meta = item == null ? null : item.getItemMeta();
        String s = meta == null ? null : meta.getPersistentDataContainer().get(DEVICE_KEY, PersistentDataType.STRING);
        try {
            return Optional.ofNullable(s).map(UUID::fromString);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Lee solo el PDC: un ítem con el mismo modelo o nombre pero sin la clave no es un dispositivo. */
    public Optional<String> idOf(ItemStack item) {
        ItemMeta meta = item == null ? null : item.getItemMeta();
        return meta == null ? Optional.empty()
                : Optional.ofNullable(meta.getPersistentDataContainer().get(ID_KEY, PersistentDataType.STRING));
    }
}
